"""Batch-import ModelForge NPU SOPs and official corpus docs via live REST API.

Usage:
    set MODELFORGE_USER=<user>
    set MODELFORGE_PASSWORD=<password>
    python scripts/knowledge/import_corpus.py --base-url http://127.0.0.1:8080 --run-rag-smoke
"""

from __future__ import annotations

import argparse
import getpass
import json
import os
import time
import urllib.error
import urllib.request
import uuid
from pathlib import Path

ROOT_DIR = Path(__file__).resolve().parents[2]
DEFAULT_SOP_DIR = ROOT_DIR / "npu-inference-platform-backend" / "docs" / "knowledge"
DEFAULT_CORPUS_DIR = ROOT_DIR / "npu-inference-platform-backend" / "docs" / "knowledge_corpus"

SMOKE_QUERIES = [
    "NPU 板端部署前需要做哪些环境检查，常见报错怎么排查？",
    "ONNX 模型外部权重(External Data)和显存优化有哪些关键机制？",
    "vLLM PagedAttention 如何管理 KV Cache 显存分页与调度？",
]


def _json_request(
    base_url: str,
    path: str,
    *,
    method: str = "GET",
    token: str | None = None,
    payload: dict | None = None,
    timeout: float = 60.0,
) -> dict:
    url = base_url.rstrip("/") + path
    headers = {"Accept": "application/json"}
    data = None
    if token:
        headers["Authorization"] = f"Bearer {token}"
    if payload is not None:
        headers["Content-Type"] = "application/json"
        data = json.dumps(payload, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode("utf-8"))


def _multipart_upload(
    base_url: str,
    token: str,
    file_path: Path,
    timeout: float = 180.0,
) -> dict:
    boundary = f"----ModelForgeBoundary{uuid.uuid4().hex}"
    file_bytes = file_path.read_bytes()
    filename = file_path.name
    body = b"".join(
        [
            f"--{boundary}\r\n".encode("utf-8"),
            f'Content-Disposition: form-data; name="file"; filename="{filename}"\r\n'.encode("utf-8"),
            b"Content-Type: text/markdown; charset=utf-8\r\n\r\n",
            file_bytes,
            f"\r\n--{boundary}--\r\n".encode("utf-8"),
        ]
    )
    url = base_url.rstrip("/") + "/documents/upload"
    req = urllib.request.Request(
        url,
        data=body,
        headers={
            "Authorization": f"Bearer {token}",
            "Content-Type": f"multipart/form-data; boundary={boundary}",
            "Content-Length": str(len(body)),
        },
        method="POST",
    )
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode("utf-8"))


def main() -> int:
    parser = argparse.ArgumentParser(description="Batch-import ModelForge knowledge corpus")
    parser.add_argument("--base-url", default=os.environ.get("MODELFORGE_BASE_URL", "http://127.0.0.1:8080"))
    parser.add_argument("--username", default=os.environ.get("MODELFORGE_USER", ""))
    parser.add_argument("--password", default=os.environ.get("MODELFORGE_PASSWORD", ""))
    parser.add_argument("--sop-dir", default=str(DEFAULT_SOP_DIR))
    parser.add_argument("--corpus-dir", default=str(DEFAULT_CORPUS_DIR))
    parser.add_argument("--skip-existing", action="store_true", default=True)
    parser.add_argument("--no-skip-existing", action="store_false", dest="skip_existing")
    parser.add_argument("--run-rag-smoke", action="store_true")
    args = parser.parse_args()

    username = args.username.strip() or input("ModelForge username: ").strip()
    password = args.password or getpass.getpass("ModelForge password: ")

    login_res = _json_request(
        args.base_url,
        "/auth/login",
        method="POST",
        payload={"name": username, "password": password},
    )
    if login_res.get("code") != 200:
        raise RuntimeError(f"Login failed: {login_res}")
    token = login_res["data"]["token"]
    print(f"Authenticated as user={login_res['data']['name']} (id={login_res['data']['userId']}, role={login_res['data']['role']})")

    existing_docs = _json_request(args.base_url, "/documents", token=token).get("data") or []
    existing_titles = {doc["title"] for doc in existing_docs}
    print(f"Existing documents before import: {len(existing_docs)}")

    sop_files = sorted(Path(args.sop_dir).glob("*.md")) if Path(args.sop_dir).is_dir() else []
    corpus_files = sorted(
        p for p in Path(args.corpus_dir).glob("[0-9]*.md")
    ) if Path(args.corpus_dir).is_dir() else []
    all_files = sop_files + corpus_files
    print(f"Discovered files: {len(sop_files)} SOPs + {len(corpus_files)} corpus docs = {len(all_files)} total")

    uploaded = 0
    skipped = 0
    total_start = time.perf_counter()

    for idx, path in enumerate(all_files, start=1):
        if args.skip_existing and path.name in existing_titles:
            skipped += 1
            continue
        t0 = time.perf_counter()
        res = _multipart_upload(args.base_url, token, path)
        elapsed = time.perf_counter() - t0
        if res.get("code") != 200:
            raise RuntimeError(f"Upload failed for {path.name}: {res}")
        doc_id = res["data"]
        uploaded += 1
        print(f"[{idx:02d}/{len(all_files):02d}] uploaded id={doc_id:<4} chars={len(path.read_text(encoding='utf-8')):<7} time={elapsed:5.2f}s  {path.name}", flush=True)

    docs_after = _json_request(args.base_url, "/documents", token=token).get("data") or []
    total_chunks = sum(int(doc.get("chunkCount") or 0) for doc in docs_after)
    total_elapsed = time.perf_counter() - total_start
    print("\n=== IMPORT SUMMARY ===")
    print(f"Uploaded this run: {uploaded}, Skipped: {skipped}, Elapsed: {total_elapsed:.2f}s")
    print(f"User total docs: {len(docs_after)}, User total chunks: {total_chunks}")

    if docs_after:
        sample_id = docs_after[0]["id"]
        detail = _json_request(args.base_url, f"/documents/{sample_id}", token=token).get("data") or {}
        sample_chunks = detail.get("chunks") or []
        models = sorted({c.get("embeddingModel") or "NULL" for c in sample_chunks})
        print(f"Latest doc '{detail.get('title')}' chunks={len(sample_chunks)} embeddingModels={models}")

    if args.run_rag_smoke:
        print("\n=== RAG RETRIEVAL & QA SMOKE TEST ===")
        for q_idx, question in enumerate(SMOKE_QUERIES, start=1):
            t0 = time.perf_counter()
            rag_res = _json_request(
                args.base_url,
                "/rag/chat",
                method="POST",
                token=token,
                payload={"question": question},
                timeout=60.0,
            )
            dt = time.perf_counter() - t0
            if rag_res.get("code") != 200:
                print(f"[Q{q_idx}] FAILED HTTP/Biz: {rag_res}")
                continue
            data = rag_res["data"]
            sources = data.get("sources") or []
            answer = (data.get("answer") or "").replace("\n", " ")[:180]
            print(f"[Q{q_idx}] time={dt:.2f}s sources={len(sources)} convId={data.get('conversationId')}")
            for s in sources[:3]:
                print(f"      score={s.get('score'):.4f} chunkId={s.get('chunkId')} title={s.get('title')}")
            print(f"      answer_preview={answer}...")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
