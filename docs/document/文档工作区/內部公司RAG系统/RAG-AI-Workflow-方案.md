# RAG 微服务架构 + AI 编程工作流：经济型全栈方案

> 编写日期：2026-05-14 | 场景：内部公司 RAG 项目展示 | 目标：经济、高性价比、可落地

---

## 二、AI 编程工作流（链式）

这是核心：用 AI 工具链把 RAG 项目从零搭建到上线，每一步精确到模型、工具、Skill。

```
Phase 1          Phase 2          Phase 3          Phase 4          Phase 5
需求分析    →    架构设计    →    编码实现    →    测试审查    →    部署运维
(30min)          (1h)             (3-4h)           (1h)             (1h)
```

### Phase 1：需求分析 & 技术选型

**使用模型**: GPT-5.5 (xhigh reasoning) — 复杂推理场景

| 步骤 | 做什么 | AI 工具 | 产出 |
|------|--------|---------|------|
| 1.1 | 梳理 RAG 业务需求、QPS 预估、文档类型 | Codex Chat + GPT-5.5 | 需求文档 PRD |
| 1.2 | 技术栈对比选型（向量库、Embedding 模型、LLM） | Codex + 联网搜索 | 技术选型表 |
| 1.3 | 成本估算（Token 消耗、服务器、向量库） | 手动计算 + AI 辅助 | 预算表 |

**Skill 加持**: `openai-docs` — 查询最新 Embedding / LLM 模型和定价

---

### Phase 2：架构设计 & 接口定义

**使用模型**: GPT-5.5 (high reasoning) — 需要精确架构输出

| 步骤 | 做什么 | AI 工具 | 产出 |
|------|--------|---------|------|
| 2.1 | 微服务拆分、服务边界定义 | Codex 对话式设计 | 架构图 (Mermaid) |
| 2.2 | RESTful API 设计 (OpenAPI 3.0) | Codex 生成 OpenAPI spec | `openapi.yaml` |
| 2.3 | 数据库 Schema 设计 | Codex 生成 DDL | `schema.sql` |
| 2.4 | Proto/gRPC 定义（服务间通信） | Codex 生成 `.proto` | `rag.proto` |

---

### Phase 3：编码实现（核心阶段）

这是工作流最密集的环节，用 **分层并行** 策略：

```
                    +-- Worker A: api-gateway (Nginx/Kong 配置)
Coordinator ────────+-- Worker B: ingestion-service (文档解析+Embedding)
   (Codex)          +-- Worker C: retrieval-service (向量检索+Rerank)
                    +-- Worker D: generation-service (LLM 调用+流式)
                    +-- Worker E: auth-service (JWT 鉴权)
```

**使用模型分配**:

| 任务类型 | 推荐模型 | 原因 |
|----------|----------|------|
| 复杂业务逻辑 (RAG pipeline) | GPT-5.5 | 最强推理，一次写对 |
| 样板代码 (CRUD、配置、Dockerfile) | GPT-5.4-mini | 便宜、快 |
| 前端/Admin 面板 | GPT-5.4 | 性价比平衡 |
| 代码审查 & 重构 | GPT-5.5 | 需要深度理解 |

**Skill 加持**:

| Skill | 用途 |
|-------|------|
| `openai-docs` | Embedding API 调用方式、最新模型参数 |
| `browser-use:browser` | 跑起来后浏览器测试 API / SSE 流式 |
| `github:yeet` | 代码推送到 GitHub，创建 PR |

**并行编码策略**:

```bash
# 用 Codex spawn_agent 并行启动 5 个 Worker
# 每个 Worker 负责一个微服务，互不冲突

Worker A: 写 api-gateway 配置 (Kong declarative config + Docker)
Worker B: 写 ingestion-service (FastAPI + unstructured + openai embedding)
Worker C: 写 retrieval-service (FastAPI + pymilvus + BM25)
Worker D: 写 generation-service (FastAPI + SSE streaming)
Worker E: 写 auth-service (FastAPI + JWT + PostgreSQL)
```

**关键代码生成提示词模板**:

```
"用 FastAPI 实现 ingestion-service:
 - POST /ingest 接收 PDF/Word/Markdown
 - 用 unstructured 库解析文档
 - 用 text-embedding-3-small 做向量化
 - 分块策略: chunk_size=512, overlap=50
 - 写入 Milvus Lite collection
 - 返回 document_id 和 chunk 数量
 - 加上完整的错误处理和日志"
```

---

### Phase 4：测试 & 审查

| 步骤 | 做什么 | AI 工具 | 产出 |
|------|--------|---------|------|
| 4.1 | 单元测试生成 (pytest) | Codex 自动生成 | `tests/` |
| 4.2 | API 集成测试 | Codex + pytest | `test_api.py` |
| 4.3 | 代码审查 (找 bug/安全漏洞) | Codex Review 模式 | Review 报告 |
| 4.4 | RAG 质量评估 (检索命中率) | 手动 + 脚本 | 评估报告 |

---

### Phase 5：部署 & 运维

| 步骤 | 做什么 | AI 工具 | 产出 |
|------|--------|---------|------|
| 5.1 | Docker Compose 一键部署 | Codex 生成 | `docker-compose.yml` |
| 5.2 | CI/CD (GitHub Actions) | Codex + `github:gh-fix-ci` | `.github/workflows/` |
| 5.3 | 监控 (Prometheus + Grafana) | Codex 生成配置 | `prometheus.yml` |
| 5.4 | API 文档 (Swagger UI) | FastAPI 自动生成 | `/docs` |

---

## 三、模型选择矩阵（2026年5月）

### 编程用模型

| 模型 | 单价 (每百万 token) | 适用场景 | 推荐度 |
|------|---------------------|----------|--------|
| **GPT-5.4-mini** | $0.15 / $0.60 (输入/输出) | CRUD、配置、Dockerfile、简单测试 | ★★★★★ 主力 |
| **GPT-5.4** | $1.10 / $4.40 | 中等复杂度、前端、API 设计 | ★★★★ |
| **GPT-5.5** | $2.50 / $10.00 | 复杂架构、RAG pipeline、代码审查 | ★★★★ 关键节点 |
| **Claude 4 Sonnet** | $1.00 / $4.00 | 长上下文代码审查、重构 | ★★★ 辅助 |
| **DeepSeek V3** | ¥1 / ¥4 (约$0.14/$0.56) | 低成本替代，中文友好 | ★★★ 省钱 |

### RAG 项目运行时模型

| 组件 | 推荐模型 | 单价 | 月费估算 (1万次/天) |
|------|----------|------|---------------------|
| **Embedding** | text-embedding-3-small (OpenAI) | $0.02/1M tokens | ~$10/月 |
| **Embedding(国产)** | BGE-M3 (本地部署) | 免费 | $0 (需要 GPU) |
| **LLM 问答** | DeepSeek V3 (API) | ¥1/1M 输入 ¥4/1M 输出 | ~$80/月 |
| **LLM 问答(备选)** | GPT-5.4-mini | $0.15/$0.60 | ~$120/月 |
| **Rerank** | BGE-Reranker-v2-m3 (本地) | 免费 | $0 |

### 性价比最优组合

```
编程阶段:    GPT-5.4-mini (主力) + GPT-5.5 (关键节点)
RAG 运行时:  DeepSeek V3 (LLM) + BGE-M3 (Embedding, 本地) + BGE-Reranker (本地)
```

---

## 四、软件 & 基础设施

| 类别 | 软件 | 版本 | 用途 | 费用 |
|------|------|------|------|------|
| **向量数据库** | Milvus Lite | 2.5+ | 轻量向量存储，无需独立部署 | 免费 |
| **缓存** | Redis Stack | 7.4+ | 缓存检索结果 + 会话状态 | 免费 |
| **对象存储** | MinIO | 最新 | 文档原文存储 | 免费 |
| **数据库** | PostgreSQL | 17 | 用户/权限/日志 | 免费 |
| **API 网关** | Kong OSS | 4.x | 限流、鉴权、路由 | 免费 |
| **容器** | Docker + Compose | 27+ | 一键部署 | 免费 |
| **监控** | Prometheus + Grafana | 最新 | 服务监控 & 告警 | 免费 |
| **CI/CD** | GitHub Actions | - | 自动测试/部署 | 免费(公开库) |
| **IDE** | VS Code + Codex 插件 | - | AI 辅助编程 | $10/月 (Codex Pro) |
| **文档解析** | unstructured (Python) | 0.16+ | PDF/Word/Markdown/PPT 解析 | 免费 |

---

## 五、Skills 清单（Codex 内置能力）

开发过程中可直接调用的 Skill：

| Skill | 阶段 | 触发方式 |
|-------|------|----------|
| `openai-docs` | 全阶段 | 查 API 用法、模型定价 |
| `browser-use:browser` | Phase 3-4 | 浏览器测试 API / SSE / Swagger |
| `github:yeet` | Phase 3-5 | 推送代码、创建 PR |
| `github:gh-fix-ci` | Phase 5 | CI 挂了自动修 |
| `github:gh-address-comments` | Phase 4 | 处理 PR Review 意见 |
| `spreadsheets:Spreadsheets` | Phase 1 | 成本估算表 |
| `documents:Documents` | Phase 1 | 需求文档/设计文档 |

---

## 六、链式工作流速查卡

这是你每天打开 Codex 后的执行链条：

```
1. 打开 Codex → 描述今天要做的模块
2. Codex 自动分析 → 给出实现计划
3. 确认计划 → spawn_agent 并行启动多个 Worker 编码
4. 每个 Worker 完成后 → 自动运行 pytest
5. 全部通过 → browser-use 打开 Swagger 手动验证
6. github:yeet → 推送 + 创建 PR
7. github:gh-address-comments → 处理 Review 意见
8. 合并 → docker-compose up → 部署
9. browser-use → 打开生产环境验证
```

---

## 七、成本总览

### 一次性投入

| 项目 | 金额 |
|------|------|
| Codex Pro 年付 | ~$120/年 ($10/月) |
| **小计** | **$120** |

### 月运营成本（以 1 万次 RAG 问答/天 为例）

| 项目 | 月费 |
|------|------|
| LLM API (DeepSeek V3) | ~$80 |
| Embedding API (OpenAI, 按文档量) | ~$10 |
| 服务器 (阿里云/腾讯云 4C8G × 2) | ~$80 |
| 开发者 Codex Pro (2 人) | ~$20 |
| 域名 + SSL | ~$5 |
| **月费合计** | **~$195/月** |

### 经济型替代方案（进一步省钱）

| 方案 | 省哪里 | 月费降到 |
|------|--------|----------|
| Embedding 换 BGE-M3 本地部署 | 省 $10/月 | ~$185 |
| LLM 换 Qwen3-8B 本地部署 (需 GPU) | 省 $80/月，但需一台 GPU 服务器 | ~$105 + GPU 电费 |
| 仅用 1 台服务器 (4C16G) 跑全部 | 省 $40/月 | ~$145 |

---

## 八、推荐起步方案（¥ 预算）

> 汇率按 1 USD ≈ 7.2 CNY

| 阶段 | 做什么 | 费用 (¥) | 时间 |
|------|--------|----------|------|
| **开发期** | Codex Pro + 个人电脑 | ¥0 (已有) | 2-3 天 |
| **试运行** | 1 台云服务器 + DeepSeek API + OpenAI Embedding | ¥600/月 | 1 个月 |
| **正式上线** | 2 台云服务器 + 同上 | ¥1,200/月 | 持续 |

**总结：月费约 ¥1,200-1,400（≈$165-195），一次性 ¥0 起步，用个人电脑开发即可。性价比最优方案是 DeepSeek V3 做 LLM + BGE-M3 本地做 Embedding。**

---

## 附录：快速启动命令

```bash
# 1. 克隆模板
git clone <your-rag-repo>
cd rag-microservices

# 2. 启动全部服务
docker-compose up -d

# 3. 验证
curl http://localhost:8001/health
curl http://localhost:8002/health
curl http://localhost:8003/docs  # Swagger UI

# 4. 上传测试文档
curl -X POST http://localhost:8001/ingest \
  -F "file=@test.pdf" \
  -F "collection=demo"

# 5. 提问
curl -X POST http://localhost:8003/chat \
  -H "Content-Type: application/json" \
  -d '{"query":"什么是 RAG？","collection":"demo"}'
```

---

*文档结束。有任何环节需要展开，随时说。*
