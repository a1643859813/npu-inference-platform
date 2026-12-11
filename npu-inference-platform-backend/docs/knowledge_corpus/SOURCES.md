# ModelForge 官方开源技术文档语料清单（约 2,000 切片规模）

说明：以下文档全部原样抓取自各项目官方 GitHub 公开仓库（未编造或填充任何文本），配合 `docs/knowledge/` 现有 3 份中文 NPU SOP，在 Markdown 结构感知滑窗切片（目标 600 字 / 上限 750 字 / 重叠 80 字）下合计约 2,000 片。

| 序号 | 文件名 | 领域 | 主题 | 来源仓库 | 字符数 | 字节数 | Markdown切片数(600/80) | 固定切片数(500) | 原始 URL |
|---|---|---|---|---|---:|---:|---:|---:|---|
| 1 | `01_ascend_mindspeed_llm.md` | `ascend` | Ascend MindSpeed-LLM 昇腾大模型训练与推理指南 | `Ascend/MindSpeed-LLM` | 16,046 | 21,247 | 37 | 33 | https://raw.githubusercontent.com/Ascend/MindSpeed-LLM/master/README.md |
| 2 | `02_vllm_ascend_readme.md` | `ascend` | vLLM-Ascend 昇腾 NPU 大模型推理适配指南 | `vllm-project/vllm-ascend` | 11,642 | 11,649 | 25 | 24 | https://raw.githubusercontent.com/vllm-project/vllm-ascend/main/README.md |
| 3 | `03_ascend_pytorch_readme.md` | `ascend` | Ascend PyTorch (torch_npu) 昇腾 NPU 适配总览 | `Ascend/pytorch` | 7,340 | 10,404 | 15 | 15 | https://raw.githubusercontent.com/Ascend/pytorch/master/README.zh.md |
| 4 | `04_ascend_msmodeling_matrix.md` | `ascend` | 华为昇腾 NPU 大模型支持与特性矩阵 | `Ascend/msmodeling` | 6,819 | 12,623 | 16 | 14 | https://raw.githubusercontent.com/Ascend/msmodeling/master/docs/zh/user_guide/support_matrix/support_matrix_user_guide.md |
| 5 | `05_ascend_mindie_sd_arch.md` | `ascend` | 华为昇腾 MindIE-SD 推理架构设计 | `Ascend/MindIE-SD` | 2,872 | 5,218 | 6 | 6 | https://raw.githubusercontent.com/Ascend/MindIE-SD/dev/docs/zh/architecture.md |
| 6 | `06_onnx_ir_spec.md` | `onnx` | ONNX 中间表示(IR)与模型图规范 | `onnx/onnx` | 48,403 | 48,465 | 112 | 97 | https://raw.githubusercontent.com/onnx/onnx/main/docs/IR.md |
| 7 | `07_onnx_python_api.md` | `onnx` | ONNX 模型构建、校验与检查 Python API | `onnx/onnx` | 16,773 | 16,773 | 40 | 34 | https://raw.githubusercontent.com/onnx/onnx/main/docs/PythonAPIOverview.md |
| 8 | `08_onnxruntime_memory_optimizer.md` | `onnx` | ONNX Runtime 显存/内存优化架构指南 | `microsoft/onnxruntime` | 15,495 | 15,495 | 30 | 31 | https://raw.githubusercontent.com/microsoft/onnxruntime/main/docs/Memory_Optimizer.md |
| 9 | `09_onnx_versioning.md` | `onnx` | ONNX 算子集(Opset)与版本兼容规范 | `onnx/onnx` | 13,383 | 13,383 | 34 | 27 | https://raw.githubusercontent.com/onnx/onnx/main/docs/Versioning.md |
| 10 | `10_onnx_external_data.md` | `onnx` | ONNX 超大模型外部权重存储(External Data)规范 | `onnx/onnx` | 4,550 | 4,550 | 10 | 10 | https://raw.githubusercontent.com/onnx/onnx/main/docs/ExternalData.md |
| 11 | `11_onnx_overview.md` | `onnx` | ONNX 架构总览、计算图与张量模型基础 | `onnx/onnx` | 2,579 | 2,581 | 7 | 6 | https://raw.githubusercontent.com/onnx/onnx/main/docs/Overview.md |
| 12 | `12_peft_quantization.md` | `quantization` | PEFT QLoRA/GPTQ/AWQ 量化适配器微调与推理指南 | `huggingface/peft` | 20,882 | 20,889 | 48 | 42 | https://raw.githubusercontent.com/huggingface/peft/main/docs/source/developer_guides/quantization.md |
| 13 | `13_trtllm_quantization.md` | `quantization` | TensorRT-LLM FP8/INT8/AWQ/SmoothQuant 量化技术文档 | `NVIDIA/TensorRT-LLM` | 14,615 | 14,615 | 29 | 30 | https://raw.githubusercontent.com/NVIDIA/TensorRT-LLM/main/docs/source/features/quantization.md |
| 14 | `14_llamacpp_quantize.md` | `quantization` | llama.cpp GGUF 模型量化与混合精度指南 | `ggml-org/llama.cpp` | 14,591 | 14,641 | 33 | 30 | https://raw.githubusercontent.com/ggml-org/llama.cpp/master/tools/quantize/README.md |
| 15 | `15_lmdeploy_kv_quant_zh.md` | `quantization` | LMDeploy KV Cache INT8/INT4 量化中文指南 | `InternLM/lmdeploy` | 8,122 | 10,786 | 17 | 17 | https://raw.githubusercontent.com/InternLM/lmdeploy/main/docs/zh_cn/quantization/kv_quant.md |
| 16 | `16_hf_quantization_overview.md` | `quantization` | Transformers 模型量化方案全景指南(BitsAndBytes/AWQ/GPTQ/FP8) | `huggingface/transformers` | 6,073 | 6,079 | 15 | 13 | https://raw.githubusercontent.com/huggingface/transformers/main/docs/source/en/quantization/overview.md |
| 17 | `17_lmdeploy_w4a16_zh.md` | `quantization` | LMDeploy W4A16/AWQ 权重量化中文指南 | `InternLM/lmdeploy` | 3,846 | 5,288 | 8 | 8 | https://raw.githubusercontent.com/InternLM/lmdeploy/main/docs/zh_cn/quantization/w4a16.md |
| 18 | `18_llamacpp_server.md` | `serving` | llama.cpp 推理服务架构与参数手册 | `ggml-org/llama.cpp` | 148,524 | 148,589 | 316 | 298 | https://raw.githubusercontent.com/ggml-org/llama.cpp/master/tools/server/README.md |
| 19 | `19_llamacpp_build.md` | `serving` | llama.cpp 异构硬件后端编译与部署 | `ggml-org/llama.cpp` | 49,156 | 49,167 | 114 | 99 | https://raw.githubusercontent.com/ggml-org/llama.cpp/master/docs/build.md |
| 20 | `20_triton_model_config.md` | `serving` | Triton Inference Server 模型配置(config.pbtxt)与动态批处理 | `triton-inference-server/server` | 34,723 | 35,045 | 75 | 70 | https://raw.githubusercontent.com/triton-inference-server/server/main/docs/user_guide/model_configuration.md |
| 21 | `21_vllm_metrics.md` | `serving` | vLLM 推理吞吐、延迟与 KV Cache 监控指标规范 | `vllm-project/vllm` | 34,112 | 34,130 | 79 | 69 | https://raw.githubusercontent.com/vllm-project/vllm/main/docs/design/metrics.md |
| 22 | `22_trtllm_readme.md` | `serving` | TensorRT-LLM 高性能大模型推理引擎特性总览 | `NVIDIA/TensorRT-LLM` | 32,233 | 33,019 | 77 | 65 | https://raw.githubusercontent.com/NVIDIA/TensorRT-LLM/main/README.md |
| 23 | `23_triton_metrics.md` | `serving` | Triton Prometheus 推理指标采集与延迟观测规范 | `triton-inference-server/server` | 30,376 | 30,378 | 67 | 61 | https://raw.githubusercontent.com/triton-inference-server/server/main/docs/user_guide/metrics.md |
| 24 | `24_hf_kv_cache.md` | `serving` | Transformers KV Cache 机制、静态缓存与显存管理 | `huggingface/transformers` | 25,680 | 25,910 | 58 | 52 | https://raw.githubusercontent.com/huggingface/transformers/main/docs/source/en/kv_cache.md |
| 25 | `25_vllm_paged_attention.md` | `serving` | vLLM PagedAttention 显存分页与 KV Cache 管理原理 | `vllm-project/vllm` | 21,270 | 21,272 | 47 | 43 | https://raw.githubusercontent.com/vllm-project/vllm/main/docs/design/paged_attention.md |
| 26 | `26_llamacpp_function_calling.md` | `serving` | llama.cpp 工具调用与结构化输出协议规范 | `ggml-org/llama.cpp` | 21,081 | 21,081 | 39 | 43 | https://raw.githubusercontent.com/ggml-org/llama.cpp/master/docs/function-calling.md |
| 27 | `27_vllm_plugin_system.md` | `serving` | vLLM 硬件/模型插件扩展机制(NPU/加速器接入设计) | `vllm-project/vllm` | 20,454 | 20,514 | 49 | 41 | https://raw.githubusercontent.com/vllm-project/vllm/main/docs/design/plugin_system.md |
| 28 | `28_vllm_arch_overview.md` | `serving` | vLLM 架构设计总览(PagedAttention/调度器) | `vllm-project/vllm` | 17,025 | 17,025 | 38 | 35 | https://raw.githubusercontent.com/vllm-project/vllm/main/docs/design/arch_overview.md |
| 29 | `29_triton_optimization.md` | `serving` | Triton 推理吞吐与并发批处理性能优化指南 | `triton-inference-server/server` | 14,428 | 14,428 | 34 | 29 | https://raw.githubusercontent.com/triton-inference-server/server/main/docs/user_guide/optimization.md |
| 30 | `30_triton_model_management.md` | `serving` | Triton 模型动态上下线与版本灰度管理 | `triton-inference-server/server` | 12,598 | 12,598 | 30 | 26 | https://raw.githubusercontent.com/triton-inference-server/server/main/docs/user_guide/model_management.md |
| 31 | `31_lmdeploy_readme_zh.md` | `serving` | LMDeploy 中文大模型量化与 TurboMind 推理部署指南 | `InternLM/lmdeploy` | 11,849 | 14,683 | 27 | 24 | https://raw.githubusercontent.com/InternLM/lmdeploy/main/README_zh-CN.md |
| 32 | `32_sglang_readme.md` | `serving` | SGLang 结构化生成与 RadixAttention 高并发推理总览 | `sgl-project/sglang` | 9,351 | 9,358 | 23 | 19 | https://raw.githubusercontent.com/sgl-project/sglang/main/README.md |
| 33 | `33_vllm_multiprocessing.md` | `serving` | vLLM 多进程与分布式 Tensor/Pipeline 并行架构 | `vllm-project/vllm` | 8,321 | 8,321 | 18 | 17 | https://raw.githubusercontent.com/vllm-project/vllm/main/docs/design/multiprocessing.md |
| 34 | `34_llamacpp_readme.md` | `serving` | llama.cpp 项目总览与端侧/异构推理能力 | `ggml-org/llama.cpp` | 6,262 | 6,262 | 14 | 13 | https://raw.githubusercontent.com/ggml-org/llama.cpp/master/README.md |
| 35 | `35_vllm_readme.md` | `serving` | vLLM 高吞吐推理引擎特性与硬件生态总览 | `vllm-project/vllm` | 5,789 | 5,792 | 14 | 12 | https://raw.githubusercontent.com/vllm-project/vllm/main/README.md |
| 36 | `36_llamacpp_multimodal.md` | `serving` | llama.cpp 多模态推理与视觉投影(mmproj)指南 | `ggml-org/llama.cpp` | 5,053 | 5,053 | 11 | 11 | https://raw.githubusercontent.com/ggml-org/llama.cpp/master/docs/multimodal.md |
| 37 | `37_triton_architecture.md` | `serving` | Triton Inference Server 网关与调度器系统架构 | `triton-inference-server/server` | 3,232 | 3,232 | 7 | 7 | https://raw.githubusercontent.com/triton-inference-server/server/main/docs/user_guide/architecture.md |
| 38 | `38_lmdeploy_turbomind_zh.md` | `serving` | LMDeploy TurboMind 高性能推理引擎中文配置 | `InternLM/lmdeploy` | 2,927 | 5,133 | 8 | 6 | https://raw.githubusercontent.com/InternLM/lmdeploy/main/docs/zh_cn/inference/turbomind.md |
| 39 | `39_llamafactory_readme_zh.md` | `models` | LLaMA-Factory 中文微调(SFT/LoRA/RLHF)与部署手册 | `hiyouga/LLaMA-Factory` | 62,150 | 71,430 | 127 | 125 | https://raw.githubusercontent.com/hiyouga/LLaMA-Factory/main/README_zh.md |
| 40 | `40_ms_swift_readme_zh.md` | `models` | ModelScope SWIFT 中文大模型训练、量化与 Ascend NPU 部署 | `modelscope/ms-swift` | 25,962 | 33,101 | 55 | 52 | https://raw.githubusercontent.com/modelscope/ms-swift/main/README_CN.md |
| 41 | `41_qwen25_readme.md` | `models` | Qwen2.5 模型族规格、上下文窗口与部署说明 | `QwenLM/Qwen2.5` | 24,685 | 24,732 | 56 | 50 | https://raw.githubusercontent.com/QwenLM/Qwen2.5/main/README.md |
| 42 | `42_deepseek_v3_readme.md` | `models` | DeepSeek-V3 MoE 架构、FP8 训练与本地推理部署 | `deepseek-ai/DeepSeek-V3` | 20,837 | 20,851 | 47 | 42 | https://raw.githubusercontent.com/deepseek-ai/DeepSeek-V3/main/README.md |
| 43 | `43_hf_generation_strategies.md` | `models` | Transformers 文本生成解码策略(Beam/Sampling/Speculative) | `huggingface/transformers` | 19,650 | 19,697 | 49 | 40 | https://raw.githubusercontent.com/huggingface/transformers/main/docs/source/en/generation_strategies.md |
| 44 | `44_deepseek_r1_readme.md` | `models` | DeepSeek-R1 推理模型、蒸馏小模型与本地服务部署 | `deepseek-ai/DeepSeek-R1` | 19,346 | 20,736 | 39 | 39 | https://raw.githubusercontent.com/deepseek-ai/DeepSeek-R1/main/README.md |
| 45 | `45_peft_readme.md` | `models` | PEFT (LoRA/QLoRA) 参数高效微调与适配器合并指南 | `huggingface/peft` | 12,241 | 12,250 | 32 | 25 | https://raw.githubusercontent.com/huggingface/peft/main/README.md |

- 开源语料文档：**45 份**，总字符 **913,346**，平均每份 **20,296 字符**，Markdown 感知切片 **2032 片**（固定 500 字切分 **1850 片**）
- 含 `docs/knowledge/` 3 份 NPU SOP 合计：**48 份**，总字符 **921,078**，Markdown 感知总切片 **2051 片**（固定 500 字切分约 **1866 片**）
