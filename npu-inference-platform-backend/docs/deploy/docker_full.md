# Full Docker Compose Demo

## Scope

`docker-compose.full.yml` is for GitHub demonstration and full local startup. It starts:

- MySQL
- Redis
- Spring Boot backend
- Vite frontend served by nginx

The NPU board is still an external device. The backend connects to it through SSH/SFTP using the `NPU_*` environment variables.

## Start

Create and edit a local `.env`:

```bash
cp .env.example .env
```

Set database passwords, NPU connection information, and optional AI API keys, then start:

```bash
docker compose -f docker-compose.full.yml --env-file .env up --build -d
```

## Access

Frontend:

```text
http://localhost:3000
```

Backend:

```text
http://localhost:8080
```

The frontend nginx container proxies `/api/` to `backend:8080` and removes the `/api` prefix. For example, `/api/models` becomes `/models`.

## Stop

```bash
docker compose -f docker-compose.full.yml down
```

## Logs

```bash
docker compose -f docker-compose.full.yml logs -f backend
docker compose -f docker-compose.full.yml logs -f frontend
docker compose -f docker-compose.full.yml logs -f mysql
docker compose -f docker-compose.full.yml logs -f redis
```

## Runtime Mounts

The full compose file mounts runtime directories from the host:

```text
runtime/
├── model-files/
├── npu-assets/
├── npu-temp/
└── conversion-work/
```

Expected usage:

- Put PTH / ONNX / HXNN files under `runtime/model-files`.
- Put `main_sar_json.elf` and `main_sar_batch_json.elf` under `runtime/npu-assets`.
- Use `runtime/npu-temp` for temporary NPU files.
- Use `runtime/conversion-work` for model conversion intermediate files.

These directories are ignored by Git.

## SQL Initialization

The full compose file does not mount SQL automatically yet because this repository currently has separate SQL files rather than one committed `docs/sql/init_schema.sql`.

After MySQL starts, initialize the schema manually from the SQL files in `docs/sql/`, or later add a consolidated `docs/sql/init_schema.sql` and mount it into `/docker-entrypoint-initdb.d/`.

## NPU and Conversion Tool Limits

Not containerized in this version:

- NPU board runtime
- SSH/SFTP target device
- model files and datasets
- ELF binaries
- PTH/ONNX/HXNN artifacts
- vendor HXNN conversion SDKs or Windows-only conversion tools

Reason: these assets are hardware-specific, large, sensitive, or depend on a local vendor SDK. They should be configured locally and mounted into the backend container only when needed.

## Build Check

Validate compose:

```bash
docker compose -f docker-compose.full.yml --env-file .env config
```

Build images:

```bash
docker compose -f docker-compose.full.yml --env-file .env build
```
