# RAG 智能问答系统 — 微服务架构设计

> **基于**: [RAG系统-PRD-需求文档.md](/C:/Users/Administrator/Desktop/文档工作区/RAG系统-PRD-需求文档.md)
> **版本**: v1.0

---

## 1. 服务全景

共 **8 个常驻业务服务 + 1 个按需服务 + 6 个中间件**，按职责拆分为三个面：

```
┌─────────────────────────────────────────────────┐
│                  控制面 (Java)                    │
│   Gateway · Chat-BFF · Ingestion-Orch           │
├─────────────────────────────────────────────────┤
│                  数据面 (Python)                  │
│   Retrieval-Svc · Agent-Runtime (含 LLM-Router 模块)   │
│   Ingestion-Worker · MCP-Servers (按需)                │
├─────────────────────────────────────────────────┤
│                  评测面 (Python)                  │
│   Eval-Judge                                    │
├─────────────────────────────────────────────────┤
│                  基础设施                         │
│   PG · Qdrant · Redis · MinIO · Ollama · Nginx  │
└─────────────────────────────────────────────────┘
```

---

## 2. 服务边界定义

### 2.1 Gateway（网关 + 认证授权）

| 维度 | 内容 |
|------|------|
| **技术栈** | Spring Cloud Gateway + Spring Security |
| **端口** | 8080 |
| **职责** | 统一入口、路由转发、JWT 校验、RBAC 鉴权、令牌桶限流、CORS |
| **数据主权** | 无独立存储，只持有 JWT 公钥和 RBAC 规则缓存 |
| **上游** | React 前端 |
| **下游** | Chat-BFF、Agent-Runtime（SSE 直通）、Retrieval-Svc（管理 API） |
| **边界清晰点** | 不处理业务逻辑，不做数据转换，纯粹的路由 + 安全层 |
| **为何独立** | 安全层与业务层解耦；面试展示网关模式；限流和认证集中管控 |

---

### 2.2 Chat-BFF（对话 BFF + 知识库管理）

| 维度 | 内容 |
|------|------|
| **技术栈** | Spring Boot 3 + WebFlux（SSE） |
| **端口** | 8081 |
| **职责** | 对话会话管理、SSE 流式代理、知识库 CRUD、审计日志写入、反馈收集、Catalog 配置管理（合并） |
| **数据主权** | `conversations`、`sessions`、`knowledge_bases`、`documents_meta`、`audit_logs`、`feedback` 表 —— 均属此类 |
| **上游** | Gateway |
| **下游** | Agent-Runtime（gRPC/HTTP）、PostgreSQL、Redis |
| **边界清晰点** | 只做 BFF 编排和元数据管理，不做 AI 推理，不做向量检索 |
| **为何独立** | Java 生态对 Web 层、事务管理、审计日志有天然优势；合并 Catalog（低频配置下发）减少部署单元 |

---

### 2.3 Ingestion-Orch（入库编排）

| 维度 | 内容 |
|------|------|
| **技术栈** | Spring Boot 3 |
| **端口** | 8082 |
| **职责** | 文档上传接收、入库任务状态机编排、MinIO 文件管理、任务进度查询 |
| **数据主权** | `ingestion_tasks` 表 —— 任务状态、进度、错误信息 |
| **上游** | Chat-BFF（通过 REST） |
| **下游** | MinIO、Redis（投递任务到队列） |
| **边界清晰点** | 不做解析、不分块、不向量化；只编排流程和追踪状态 |
| **边界清晰点** | 不做解析、不分块、不向量化；只编排流程和追踪状态；创建任务时从 knowledge_bases 读取分块策略注入任务消息 |

---

### 2.4 Retrieval-Svc（检索服务 + 重排序）

| 维度 | 内容 |
|------|------|
| **技术栈** | Python FastAPI |
| **端口** | 8090 |
| **职责** | 向量检索（ANN）、BM25 关键词检索、RRF 融合、Cross-Encoder Rerank（合并）、查询重写调用 |
| **数据主权** | 只读 Qdrant；不存储业务数据 |
| **上游** | Agent-Runtime（gRPC/HTTP）、Gateway（管理 API） |
| **下游** | Qdrant、LLM-Router（用于查询重写的小模型调用） |
| **边界清晰点** | 纯粹的检索管道：多路召回 → 融合 → 精排 → 返回 top-k 块 |
| **为何独立** | 核心检索链路是系统的性能瓶颈和亮点，Python 生态（sentence-transformers、FlagEmbedding）在 NLP/NN 上有不可替代性 |
| **为何合并 Rerank** | Rerank 就是检索管道末尾的一个步骤，独立部署徒增 RPC 开销 |

---

### 2.5 Agent-Runtime（Agent 运行时）

| 维度 | 内容 |
|------|------|
| **技术栈** | Python FastAPI + LangGraph |
| **端口** | 8091 |
| **职责** | 接收对话请求、LangGraph 状态机编排、Function Calling 工具调度、SSE 流式输出、会话上下文管理（Redis） |
| **数据主权** | 会话上下文缓存在 Redis；不持持久业务数据 |
| **上游** | Chat-BFF（gRPC/HTTP） |
| **下游** | Retrieval-Svc、LLM-Router、MCP-Servers（按需）、Redis |
| **边界清晰点** | Agent 的核心：思考 → 工具调用 → 观察 → 生成 循环。不做检索，不做模型推理 |
| **为何独立** | LangGraph 是 Python 生态专属，Agent 状态机复杂度独立增长 |

---

### 2.6 LLM-Router（LLM 路由）

| 维度 | 内容 |
|------|------|
| **技术栈** | Python FastAPI |
| **端口** | 8092 |
| **职责** | 按问题类型/复杂度路由到不同模型（本地 Ollama / 云端 OpenAI API / DeepSeek）、Embedding 模型调用代理、统一 LLM 调用接口 |
| **数据主权** | 无持久存储；路由策略配置 |
| **上游** | Agent-Runtime、Retrieval-Svc、Ingestion-Worker |
| **下游** | Ollama、OpenAI API |
| **边界清晰点** | 唯一直接与 LLM/Embedding 模型通信的服务；屏蔽底层模型差异 |
| **为何可选独立** | 轻量时可作为 Agent-Runtime 的 Python 子模块部署（代码模块分离、部署合一），避免额外 RPC 开销；QPS > 20 或需要多模型 AB 测试时可拆分独立部署 |

---

### 2.7 Ingestion-Worker（入库 Worker）

| 维度 | 内容 |
|------|------|
| **技术栈** | Python Celery |
| **端口** | 无（消费 Redis 队列） |
| **职责** | 消费入库任务、多格式文档解析、智能分块、调用 LLM-Router 做向量化、写入 Qdrant + PostgreSQL 完成标记 |
| **数据主权** | 更新 `ingestion_tasks` 状态；写入 Qdrant 向量 + PG 元数据 |
| **上游** | Redis Streams（由 Ingestion-Orch 投递） |
| **下游** | MinIO（读取源文件）、LLM-Router（Embedding）、Qdrant、PostgreSQL |
| **下游** | MinIO（读取源文件）、LLM-Router（Embedding）、Qdrant、PostgreSQL |
| **边界清晰点** | 纯粹的数据处理管道：解析 → 分块 → 向量化 → 存储 |
| **为何独立** | 异步解耦上传和检索；Python 生态在文档解析（PyMuPDF、python-docx、PaddleOCR）上有压倒性优势 |
| **分块策略配置** | 每个 document_type 可独立配置 chunk_size、overlap、分块策略（语义/固定窗口/递归）；在 `knowledge_bases` 表中存储策略配置，Ingestion-Orch 创建任务时注入 |

### 2.8 MCP-Servers（MCP 工具服务）

| 维度 | 内容 |
|------|------|
| **技术栈** | Python FastAPI + MCP 协议 |
| **端口** | 8093-8095（按需多实例） |
| **职责** | 提供 Agent 可调用的外部工具：企业搜索、计算器、API 网关代理、代码执行沙箱 |
| **数据主权** | 无持久存储 |
| **上游** | Agent-Runtime（MCP 协议） |
| **下游** | 外部 API、内部系统 |
| **边界清晰点** | 每个 MCP Server 是一个独立的工具能力单元 |
| **为何独立** | MCP 协议要求工具提供方与消费方解耦；按需启停，不纳入默认 docker-compose 部署 —— P2 特性仅在需要演示 Agent 工具调用时启动 |

---

### 2.9 Eval-Judge（离线评测）

| 维度 | 内容 |
|------|------|
| **技术栈** | Python Celery Beat 定时任务 |
| **端口** | 无 |
| **职责** | 定期拉取反馈数据、构造评测集、运行 RAGAS 指标（Faithfulness/Relevancy/Context Recall）、生成评测报告、写入评测看板数据 |
| **数据主权** | 评测结果写入 PG `eval_results` 表 |
| **上游** | PostgreSQL（拉取反馈和对话记录） |
| **下游** | LLM-Router、Retrieval-Svc |
| **边界清晰点** | 只读已有数据，只写评测结果；完全离线，不影响在线链路 |
| **为何常驻** | Celery Beat 定时调度，不占用常驻资源即可 |

---

## 3. 服务间通信矩阵

| 源 → 目标 | 协议 | 场景 |
|-----------|------|------|
| Gateway → Chat-BFF | HTTP REST | 所有 CRUD 和管理操作 |
| Gateway → Agent-Runtime | HTTP (SSE 直通) | 流式对话 |
| Chat-BFF → Agent-Runtime | gRPC / HTTP | 对话编排请求 |
| Chat-BFF → Ingestion-Orch | HTTP REST | 触发文档上传 |
| Ingestion-Orch → Ingestion-Worker | Redis Streams | 异步任务投递 |
| Agent-Runtime → Retrieval-Svc | gRPC | 检索请求（低延迟要求） |
| Agent-Runtime → LLM-Router | HTTP REST | LLM 生成请求 |
| Agent-Runtime → MCP-Servers | MCP 协议 | 工具调用 |
| Agent-Runtime → Redis | - | 会话上下文读写 |
| Retrieval-Svc → LLM-Router | HTTP REST | 查询重写、Rerank |
| Ingestion-Worker → LLM-Router | HTTP REST | Embedding 向量化 |
| Ingestion-Worker → Qdrant | gRPC | 向量写入与索引 |
| Eval-Judge → LLM-Router | HTTP REST | 评测 LLM 调用 |

---

## 4. 架构图

### 4.1 微服务拓扑（完整版）

```mermaid
flowchart TB
    subgraph Client["🖥️ 客户端"]
        WEB["React + Vite<br/>Ant Design Pro"]
    end

    subgraph Gateway["🔐 网关层 | :8080"]
        GW["Spring Cloud Gateway<br/>路由 · 限流 · CORS"]
        AUTH["Spring Security<br/>JWT · RBAC"]
        GW -.->|鉴权| AUTH
    end

    subgraph Control["⚙️ 控制面 — Java"]
        BFF["Chat-BFF :8081<br/>Spring Boot · WebFlux<br/>会话 · 审计 · 知识库CRUD<br/>反馈 · Catalog"]
        ORCH["Ingestion-Orch :8082<br/>Spring Boot<br/>状态机 · MinIO管理"]
    end

    subgraph Data["🧠 数据面 — Python"]
        AGENT["Agent-Runtime :8091<br/>FastAPI · LangGraph<br/>状态机 · Function Calling<br/>SSE流式"]
        RET["Retrieval-Svc :8090<br/>FastAPI<br/>向量检索 · BM25<br/>RRF融合 · Rerank"]
        ROUTER["LLM-Router :8092<br/>FastAPI (内嵌Agent-Runtime)<br/>模型路由 · Embedding代理<br/>Ollama / OpenAI / DeepSeek"]
        WORKER["Ingestion-Worker<br/>Celery · 消费Redis队列<br/>解析 · 分块 · 向量化"]
        MCP["MCP-Servers :8093+<br/>FastAPI · MCP协议<br/>搜索 · 计算器 · API代理"]
    end

    subgraph Eval["📊 评测面"]
        EVAL["Eval-Judge<br/>Celery Beat 定时<br/>RAGAS · 报告生成"]
    end

    subgraph Infra["🗄️ 基础设施 — Docker Compose"]
        Ollama["Ollama<br/>qwen2:7b · bge-m3"]
        PG[("PostgreSQL<br/>RLS · 业务数据<br/>审计日志")]
        QDR[("Qdrant<br/>向量库 · ANN检索")]
        RD[("Redis<br/>会话缓存 · 消息队列<br/>Celery Broker")]
        OBJ[("MinIO<br/>S3兼容 · 源文件")]
        Nginx["Nginx<br/>前端静态资源"]
    end

    %% 流量路径
    WEB -->|HTTPS| GW
    GW -->|REST| BFF
    GW -->|SSE直通| AGENT

    BFF -->|gRPC| AGENT
    BFF -->|REST| ORCH
    BFF -->|读写| PG
    BFF -->|会话| RD

    ORCH -->|投递任务| RD
    ORCH -->|上传文件| OBJ

    AGENT -->|gRPC| RET
    AGENT -->|REST| ROUTER
    AGENT -.->|MCP协议| MCP
    AGENT -->|会话上下文| RD

    RET -->|向量检索| QDR
    RET -->|查询重写| ROUTER

    ROUTER -->|推理| Ollama

    WORKER -->|消费任务| RD
    WORKER -->|读取源文件| OBJ
    WORKER -->|Embedding| ROUTER
    WORKER -->|写入向量| QDR
    WORKER -->|更新状态| PG

    MCP -.->|调用| ROUTER

    EVAL -->|拉取数据| PG
    EVAL -->|评测调用| ROUTER
    EVAL -->|检索验证| RET

    WEB -->|静态资源| Nginx
```

### 4.2 核心数据流（问答链路，含延迟预算）

```mermaid
sequenceDiagram
    actor User as 👤 用户
    participant GW as Gateway<br/>:8080
    participant BFF as Chat-BFF<br/>:8081
    participant Agent as Agent-Runtime<br/>:8091
    participant Ret as Retrieval-Svc<br/>:8090
    participant Router as LLM-Router<br/>:8092 (模块内嵌)
    participant QDR as Qdrant
    participant LLM as Ollama

    User->>GW: POST /chat (SSE)
    Note over GW: JWT校验 + RBAC <50ms
    GW->>BFF: 转发（非SSE路径则走此）
    GW->>Agent: SSE直通（对话路径）

    Agent->>Agent: LangGraph 状态机启动
    Agent->>Ret: gRPC 检索请求
    Note over Ret: 查询重写 → 向量检索 + BM25
    Ret->>QDR: ANN 向量检索 <100ms
    Ret->>Router: BM25 关键词扩展
    Ret->>Ret: RRF 融合 + Rerank <200ms
    Ret-->>Agent: Top-K 文档块（含引用）

    Agent->>Router: LLM Chat Completions
    Router->>LLM: /api/generate (stream)
    LLM-->>Router: token stream
    Router-->>Agent: token stream

    Agent-->>User: SSE 流式返回 + 引用溯源
    Note over Agent: 首Token <2s<br/>完整回答 <8s

    Agent->>BFF: 异步写审计日志
    BFF->>BFF: 记入 PostgreSQL
```

### 4.3 文档入库链路（异步解耦）

```mermaid
sequenceDiagram
    actor User as 👤 用户
    participant BFF as Chat-BFF
    participant Orch as Ingestion-Orch
    participant OBJ as MinIO
    participant RD as Redis
    participant Worker as Ingestion-Worker
    participant Router as LLM-Router (模块内嵌)
    participant QDR as Qdrant
    participant PG as PostgreSQL

    User->>BFF: POST /upload (multipart)
    BFF->>Orch: 创建入库任务

    Orch->>OBJ: 上传源文件
    Orch->>PG: 写入 task (status=PENDING)
    Orch->>RD: 投递任务到 Stream
    Orch-->>BFF: task_id + 状态

    BFF-->>User: {"task_id": "xxx", "status": "processing"}

    RD-->>Worker: 消费任务消息
    Worker->>OBJ: 下载源文件
    Worker->>Worker: 格式解析 (PDF/Word/...)
    Worker->>Worker: 智能分块 (语义/固定窗口)
    Worker->>Router: POST /embed (批量向量化)
    Router-->>Worker: embeddings[]
    Worker->>QDR: 写入向量 + payload
    Worker->>PG: 更新 task (status=DONE)
    Worker->>RD: 发布完成通知

    Note over Orch,User: 前端轮询 task_id 获取进度或 WebSocket 推送
```

---

### 4.4 文档预览处理流程 (F-13)

| 文档类型 | 预览方式 | 架构实现 |
|---------|---------|---------|
| PDF | 在线预览 + 命中高亮 | MinIO 直链 + PDF.js 前端渲染；高亮位置由 Retrieval-Svc 返回的 page_number + bbox 标注 |
| TXT / MD / HTML | 文本预览 + 命中高亮 | Chat-BFF 读取 PG 存储的原始文本，返回给前端渲染；高亮词由 Retrieval-Svc 返回的 chunk 偏移量标注 |
| 图片 (PNG/JPG) | 缩略图 + 原图 | MinIO 直链，Nginx 代理带过期签名的 URL；Chat-BFF 存储图片元数据 |
| DOCX / PPTX / XLSX | 提供下载链接 | 暂不实现在线编辑预览，仅 MinIO 下载直链 |

**关键设计**：文档预览的源文件统一存放在 MinIO，前端通过 Chat-BFF 获取临时访问令牌或签名 URL，避免 Gateway 暴露内部存储地址。

---


### 4.5 端到端延迟预算分解

> **目标**: 首 Token < 2s，完整回答 < 8s（~1k tokens）

| 阶段 | 参与服务 | 预算 | 说明 |
|------|---------|------|------|
| ① 认证 | Gateway | <50ms | JWT 公钥本地缓存验证，无 DB 查询 |
| ② 会话与编排 | Agent-Runtime | <100ms | LangGraph 状态机启动 + 上下文组装 |
| ③ 查询重写 | Agent-Runtime →(+LLM-Router 模块) | <150ms | 小模型 query rewrite，可选 |
| ④ 向量检索 | Retrieval-Svc → Qdrant | <100ms | ANN 检索 HNSW 索引，P99 < 300ms |
| ⑤ BM25 检索 | Retrieval-Svc (本地) | <50ms | 内置 BM25 全文检索 |
| ⑥ RRF 融合 + Rerank | Retrieval-Svc | <200ms | RRF 融合权重 + 精排模型重排 |
| ⑦ LLM 首 Token | Agent-Runtime → Ollama | <1.5s | 本地 qwen2:7b，流式首 Token |
| ⑧ 后续 Token | Ollama → Agent-Runtime | ~6s / 1k tok | ~150 tok/s 吞吐 |
| ⑨ 引用溯源 | Agent-Runtime + Retrieval-Svc | <50ms | 将 Top-K chunk 元数据附加到响应 |
| **首 Token 合计** | ①→②→③→④/⑤→⑥→⑦ | **~2s** | |
| **完整回答合计** | ①→②→③→④/⑤→⑥→⑦→⑧ | **~8s** | |

**关键观察**:
- ⑧ 是占比最长的阶段（~6s），但这是 LLM 推理的固有延迟，不由架构设计决定
- ③~⑥ 是多路召回 + 精排的耗时（~500ms），是 RAG 区别于纯 LLM 对话的代价
- 独立服务的 RPC 开销在本地部署时 <10ms/跳，不会成为瓶颈
- 如果使用云端 API（而非本地 Ollama），⑦ 和 ⑧ 的延迟取决于网络和 API 响应时间

---


## 5. 数据主权总结

| 数据 | 归属服务 | 存储 |
|------|---------|------|
| 用户/角色/权限 | Chat-BFF（Auth 模块内嵌） | PostgreSQL |
| 知识库/文档元数据 | Chat-BFF | PostgreSQL |
| 对话记录/会话 | Chat-BFF（持久）+ Agent-Runtime（缓存） | PostgreSQL + Redis |
| 审计日志 | Chat-BFF | PostgreSQL |
| 反馈数据 | Chat-BFF | PostgreSQL |
| 入库任务状态 | Ingestion-Orch + Ingestion-Worker | PostgreSQL |
| 向量/文档块 | Ingestion-Worker（写）、Retrieval-Svc（读） | Qdrant |
| 源文件 | Ingestion-Orch（写）、Ingestion-Worker（读） | MinIO |
| 会话上下文 | Agent-Runtime | Redis |
| 评测结果 | Eval-Judge | PostgreSQL |
| 路由策略/模型配置 | Agent-Runtime（LLM-Router 模块内嵌） | 配置文件 |

---

## 6. 扩展策略

| 服务 | 扩展方式 | 触发条件 |
|------|---------|---------|
| Gateway | 水平扩展（无状态） | QPS > 50 |
| Chat-BFF | 水平扩展（无状态） | QPS > 20 |
| Ingestion-Orch | 水平扩展（无状态） | 并发上传 > 10 |
| Retrieval-Svc | 水平扩展 + Qdrant 分布式 | 向量数 > 500 万 |
| Agent-Runtime | 水平扩展（会话粘性） | 并发对话 > 20 |
| Agent-Runtime（含 LLM-Router 模块） | 水平扩展（会话粘性） | 并发对话 > 20 |
| Ingestion-Worker | 增加 Celery Worker 数 | 入库积压 > 50 任务 |
| MCP-Servers | 按需启停 | Agent 工具调用频率 |

---

## 7. 面试话术要点

1. **"为什么是 8+1 个服务而不是 3 个？"**
   → 每个服务映射一个明确的业务边界。Java 负责事务性控制面，Python 负责 AI 数据面。合并同质功能（Rerank 入 Retrieval、Catalog 入 BFF、LLM-Router 入 Agent-Runtime），保留异构边界。8 个常驻服务 + 1 个按需服务（MCP-Servers），实际运行的服务并不多。

   → Docker Compose 一键部署，8 个常驻服务在 16GB 笔记本上跑得很稳。服务多不代表运维重——我们通过合并同类项把容器数从 16 降到 8，但保留了清晰的代码模块边界。
3. **"LLM-Router 为什么不完全独立？"**
   → 它作为 Agent-Runtime 的内嵌 Python 模块部署（代码边界清晰，部署合一），避免 QPS 8-12 的低并发场景下额外 RPC 开销。同时保留了独立拆分的可能性——当 QPS > 20 或需要多模型 AB 测试时，简单改几行配置就能抽出独立服务。
