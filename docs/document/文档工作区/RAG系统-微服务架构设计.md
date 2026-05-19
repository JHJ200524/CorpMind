# CorpMind RAG 系统微服务架构设计

> 文档版本：v1.0  
> 编写日期：2026-05-18  
> 适用范围：CorpMind 企业内部知识中枢 / 企业内部 RAG 智能问答系统  
> 事实来源：`pom.xml`、`frameworks/pom.xml`、`service/pom.xml`、`docs/proto/rag.proto`、`docs/document/openapi/openapi.yaml`、`resources/sql/schema.sql`、各服务 `application.yml/application.yaml` 与当前源码

## 1. 架构目标

CorpMind 面向企业内部知识检索、问答、文档入库、权限隔离和审计追踪场景，采用“Java 控制面 + Python AI 数据面 + 数据基础设施层”的分层微服务架构。系统目标不是把所有能力堆到单体服务里，而是把入口治理、认证授权、前端协议、入库编排、检索推理、模型路由、文档处理这些职责拆到边界清晰的服务中，使系统具备企业级可治理、可扩展、可观测、可演进能力。

核心设计目标：

- 统一入口：所有外部请求先进入 Gateway，统一完成认证、Header 清洗、路由级 RBAC、限流、并发控制和灰度路由。
- 控制面与 AI 数据面分离：Java 服务承载认证、BFF、任务编排和数据一致性；Python 服务承载 RAG 运行时、检索、模型路由、文档解析和向量化。
- 多租户强隔离：`domain_id` 是所有核心数据表的底层约束，数据库层通过 PostgreSQL RLS 强制隔离。
- 协议先行：外部 REST 协议以 OpenAPI 为准，跨语言内部 gRPC 以 `docs/proto/rag.proto` 为准，异步入库以 Redis Stream 消息契约为准。
- 企业级治理：支持 Token 生命周期、Refresh Token 轮转、访问令牌黑名单、审计、反馈、幂等、Outbox、灰度和可观测性扩展。
- 渐进生产化：当前仓库已有完整分层骨架与部分最小闭环，仍保留若干 MVP / stub 实现，后续可按服务边界逐步替换为真实基础设施与模型能力。

## 2. 总体拓扑

```mermaid
flowchart LR
    %% 访问端
    subgraph Client
        direction TB
        Web["Web / 管理后台"]
        ApiClient["企业内部系统 / API Client"]
    end

    %% 入口治理层
    subgraph Edge
        direction TB
        GW["corpmind-service-gateway<br/>Spring Cloud Gateway<br/>HTTP :8080"]
    end

    %% Java 控制面
    subgraph Control
        direction TB
        Auth["corpmind-service-auth<br/>HTTP :8083 / gRPC :9083<br/>认证、Token、RBAC 主体"]
        BFF["corpmind-service-chat-bff<br/>HTTP :8081<br/>会话、SSE、知识库展示"]
        Orch["corpmind-service-ingestion-orch<br/>HTTP :8082<br/>上传受理、任务编排"]
    end

    %% Python AI 数据面
    subgraph AI
        direction TB
        Agent["corpmind-service-agent-runtime<br/>HTTP :8091<br/>RAG 问答运行时"]
        Retrieval["corpmind-service-retrieval-svc<br/>HTTP :8090<br/>检索、融合、重排"]
        Router["corpmind-service-llm-router<br/>HTTP :8092<br/>模型路由、补全、Embedding"]
        Worker["corpmind-service-ingestion-worker<br/>HTTP :8093 / Worker Runner<br/>解析、切块、向量化、索引写入"]
    end

    %% 数据与基础设施层
    subgraph Infra
        direction TB
        PG[("PostgreSQL<br/>业务元数据 / RLS / Auth")]
        Redis[("Redis<br/>限流 / 黑名单 / Stream / 缓存")]
        MinIO[("MinIO<br/>原始文档对象存储")]
        Vector[("Qdrant / Vector DB<br/>向量索引")]
        Search[("OpenSearch / BM25<br/>全文索引")]
        Nacos["Nacos<br/>服务发现 / 配置"]
        Obs["Metrics / Trace / Log<br/>可观测性"]
    end

    %% 访问端 -> 网关
    Web --> GW
    ApiClient --> GW

    %% 网关 -> 控制面
    GW -->|HTTP proxy /api/v1/auth/**| Auth
    GW -->|HTTP proxy /api/v1/chat| BFF
    GW -->|HTTP proxy upload| Orch
    GW -.->|gRPC IntrospectAccessToken| Auth

    %% 控制面 -> AI 服务
    BFF -->|gRPC / Protobuf| Agent
    Agent -->|检索请求| Retrieval
    Agent -->|生成 / 工具调用 / 模型选择| Router
    Retrieval -->|重写 / 重排| Router

    %% 任务流
    Orch --> PG
    Orch --> MinIO
    Orch --> Redis
    Redis -->|Stream 消费| Worker
    Worker --> MinIO
    Worker --> Router
    Worker --> Vector
    Worker --> Search
    Worker --> PG

    %% 基础依赖
    Auth --> PG
    Auth --> Redis
    BFF --> PG
    BFF --> Redis
    GW --> Redis

    %% 服务发现
    GW -.-> Nacos
    Auth -.-> Nacos
    BFF -.-> Nacos
    Orch -.-> Nacos

    %% 可观测性
    GW -.-> Obs
    Auth -.-> Obs
    BFF -.-> Obs
    Orch -.-> Obs
    Agent -.-> Obs
    Retrieval -.-> Obs
    Router -.-> Obs
    Worker -.-> Obs
```

## 3. 分层架构

| 层级 | 组件 | 主要职责 | 不承担的职责 |
| --- | --- | --- | --- |
| 访问端 | Web、企业内部系统 | 发起登录、问答、知识库、上传、反馈、审计查询 | 不直接访问内部服务和数据层 |
| 入口治理层 | `corpmind-service-gateway` | Header 清洗、认证入口、Token 内省、路由级 RBAC、限流、聊天并发、灰度路由、路由转发 | 不做会话业务编排、资源级权限、检索策略、LLM 调用策略 |
| Java 控制面 | Auth、Chat-BFF、Ingestion-Orch | 认证授权、前端协议、会话状态、任务受理、数据一致性、对象存储写入、消息投递 | 不做模型推理、向量检索、文档重计算 |
| Python AI 数据面 | Agent-Runtime、Retrieval-Svc、LLM-Router、Ingestion-Worker | RAG 编排、检索、重写、融合、重排、模型路由、文档解析、切块、Embedding、索引写入 | 不直接暴露企业外部入口，不绕过控制面的权限上下文 |
| 数据基础设施层 | PostgreSQL、Redis、MinIO、Vector DB、Search、Nacos、可观测性组件 | 持久化、缓存、消息流、对象存储、向量索引、全文索引、服务发现、监控日志 | 不承载业务编排规则 |

## 4. 技术栈与工程结构

### 4.1 顶层工程

| 目录 | 说明 |
| --- | --- |
| `frameworks` | Java 基础能力模块，包括统一返回、异常、用户上下文、Web 异常、数据审计、可观测性、幂等、Outbox、灰度能力 |
| `service` | Java 控制面服务和 Python AI 数据面服务 |
| `docs` | OpenAPI、Proto、架构和产品文档 |
| `resources` | SQL schema 与资源文件 |

### 4.2 Java 基础框架模块

| 模块 | 职责 |
| --- | --- |
| `frameworks/common` | 公共 starter 预留模块 |
| `frameworks/convention` | 统一返回、异常、错误码、分页对象 |
| `frameworks/user` | 用户 / 租户上下文透传，承接 Gateway 注入的可信 Header |
| `frameworks/web` | MVC / WebFlux 全局异常处理与响应封装 |
| `frameworks/data` | 基础实体、审计字段、MyBatis-Plus 支撑 |
| `frameworks/observability` | 请求元数据、Trace、指标封装 |
| `frameworks/idempotency` | 幂等注解、AOP、Redis 幂等仓储 |
| `frameworks/outbox` | Outbox 事件持久化与发布 |
| `frameworks/gray` | 灰度上下文、灰度决策与路由扩展 |

### 4.3 服务清单

| 服务 | 技术栈 | 端口 | 职责 |
| --- | --- | --- | --- |
| `corpmind-service-gateway` | Spring Cloud Gateway / WebFlux | `8080` | 统一入口治理、鉴权、路由、限流、并发控制、灰度 |
| `corpmind-service-auth` | Spring Boot + WebFlux + MyBatis + gRPC | HTTP `8083` / gRPC `9083` | 登录、刷新、登出、`/me`、Token introspection、RBAC 主体输出 |
| `corpmind-service-chat-bff` | Spring Boot + WebFlux + MyBatis + gRPC Client | `8081` | 前端协议、会话、对话、知识库展示、反馈、审计、SSE 适配 |
| `corpmind-service-ingestion-orch` | Spring Boot + MVC + MyBatis + MinIO + Redis | `8082` | 上传受理、入库任务创建、对象存储写入、任务投递和状态查询 |
| `corpmind-service-agent-runtime` | Python FastAPI | `8091` | RAG 问答运行时、会话执行、SSE / 流式回答编排 |
| `corpmind-service-retrieval-svc` | Python FastAPI | `8090` | 检索、查询重写、融合、重排、阈值过滤 |
| `corpmind-service-llm-router` | Python FastAPI | `8092` | Chat Completion、Embedding、Rewrite、Rerank、模型路由 |
| `corpmind-service-ingestion-worker` | Python FastAPI + Worker Runner | `8093` | 文档解析、切块、向量化、索引写入、任务状态回写 |

## 5. 核心服务职责边界

### 5.1 Gateway

Gateway 是系统唯一外部入口，保持薄网关定位。它只处理入口治理能力，不承载业务编排。

主要职责：

- 清洗外部传入的用户相关 Header，避免伪造可信身份。
- 对公开路径和 `OPTIONS` 请求做放行判断。
- 从 `Authorization: Bearer` 中提取 Access Token。
- 通过 Auth gRPC `IntrospectAccessToken` 获取标准化主体。
- 基于 `user_id / domain_id / roles / token_version / jti` 做路由级 RBAC。
- 向下游注入可信用户 Header。
- 执行 QPS 限流、聊天并发控制、灰度路由和路由转发。

不适合放入 Gateway 的能力：

- 会话创建、对话持久化、知识库 CRUD。
- 资源级权限和复杂业务规则。
- RAG 检索策略、Prompt 选择、模型调用策略。
- 文档解析、切块、向量化和索引状态机。

### 5.2 Auth Service

Auth Service 是认证、Token 生命周期和 RBAC 主体输出中心。当前已形成轻量化 DDD 四层结构：

- `interfaces`：REST Controller、gRPC Service、请求 DTO。
- `application`：登录、刷新、登出、内省、`/me` 等应用编排。
- `domain`：用户、Access Token Claims、Refresh Token Family、Refresh Token Session、仓储接口与领域服务。
- `infrastructure`：MyBatis Mapper、JWT 编解码、Redis 黑名单、gRPC Server 生命周期、配置。

当前能力：

- `POST /api/v1/auth/login`
- `POST /api/v1/auth/refresh`
- `POST /api/v1/auth/logout`
- `GET /api/v1/auth/me`
- `AuthService.IntrospectAccessToken`
- JWT access token 签发与解析。
- Refresh Token 哈希存储、轮转和 family 撤销。
- Redis access token `jti` 黑名单。
- 基于 `users / user_password_credentials / roles / user_roles / auth_refresh_token_families / auth_refresh_tokens` 的持久化访问。

边界说明：

- 当前密码登录主线已落地。
- OAuth 路径保留接口级“未启用”占位，不应描述为真实第三方登录已生产化。
- Auth REST 与 gRPC 仅做协议适配，不承载业务规则。

### 5.3 Chat-BFF

Chat-BFF 是面向前端的协议聚合层，承接会话、对话、知识库展示、反馈、审计和 SSE 输出。

主要职责：

- 对前端暴露 `/api/v1/chat`、`/api/v1/chat/completions`、`/api/v1/conversations/**`、`/api/v1/knowledge-bases/**`、`/api/v1/feedback`、`/api/v1/audit-logs`。
- 创建和查询会话，持久化用户问题、回答状态、引用、Token 使用量、延迟等对话元数据。
- 将前端请求转换为 `ChatRequest`，通过 gRPC 调用 Agent-Runtime。
- 将 Agent-Runtime 的流式事件转换为前端 SSE 事件。
- 提供知识库、文档元数据、文档预览、统计信息等控制面查询。

不承担：

- 不直接处理大文件上传主链路。
- 不做文档解析、切块、Embedding、索引写入。
- 不实现检索和模型调用策略。

### 5.4 Ingestion-Orch

Ingestion-Orch 是入库控制面服务，负责受理和编排，不负责重计算。

主要职责：

- `POST /api/v1/knowledge-bases/{kbId}/documents/upload`
- `GET /api/v1/ingestion/tasks`
- `GET /api/v1/ingestion/tasks/{taskId}`
- `DELETE /api/v1/ingestion/tasks/{taskId}`
- 校验当前 `domain_id` 下知识库是否存在且可用。
- 将原始文档写入 MinIO。
- 写入 `documents_meta` 和 `ingestion_tasks`。
- 向 Redis Stream 投递入库任务消息。
- 查询和取消入库任务。

不承担：

- 文档解析、清洗、OCR、切块。
- Embedding、向量库写入、全文索引写入。
- 长时间 CPU / GPU 重计算。
- 复杂批处理调度。

### 5.5 Agent-Runtime

Agent-Runtime 是 RAG 问答运行时。它负责一次问答执行的 AI 编排，但不保存前端协议状态的权威数据。

主要职责：

- 接收 Chat-BFF 转发的问答请求。
- 执行检索、引用构建、模型生成、流式事件输出。
- 管理运行时会话状态和 TTL。
- 通过 Retrieval-Svc 获取候选片段。
- 通过 LLM-Router 完成生成、改写或工具型模型调用。

当前边界：

- 当前默认依赖仍可走 stub gateway，用于本地开发和最小链路验证。
- 企业级生产部署应替换为真实 Retrieval / LLM 调用链路，并补齐超时、重试、熔断、降级和质量评测。

### 5.6 Retrieval-Svc

Retrieval-Svc 是检索服务，承载 RAG 质量的核心召回和排序能力。

主要职责：

- 查询重写。
- 向量召回。
- 关键词 / BM25 召回。
- RRF 融合。
- Rerank 重排。
- `domain_id + kb_ids` 范围过滤。
- 阈值过滤和引用片段构建。

当前边界：

- 当前 rewrite / rerank client 仍有 stub 实现。
- 当前底层检索器可走内存数据集，后续应替换为 Vector DB 与全文检索引擎。

### 5.7 LLM-Router

LLM-Router 是模型访问统一门面，避免业务服务直接绑定具体模型 Provider。

主要职责：

- Chat Completion。
- Embedding。
- Query Rewrite。
- Rerank。
- 模型目录和健康检查。
- 按任务类型、成本、可用性、质量策略选择 Provider。

当前边界：

- Provider 抽象已具备。
- 当前执行层仍偏 deterministic mock provider，不应描述为已接入完整生产模型矩阵。

### 5.8 Ingestion-Worker

Ingestion-Worker 是 AI 数据面入库工作节点，负责真正的文档处理和索引写入。

主要职责：

- 消费 Redis Stream / MQ 入库任务。
- 从 MinIO 读取原始文件。
- 执行解析、清洗、切块、Embedding。
- 写入 Vector DB 和全文索引。
- 回写 `documents_meta` 与 `ingestion_tasks` 状态。
- 对失败原因分类，支持后续重试、补偿和人工排查。

当前边界：

- 已具备应用服务、端口接口、默认实现和失败分类能力。
- 真实消息消费、MinIO 读取、真实向量库和全文索引写入仍需继续补齐。

## 6. 外部 API 与网关路由

外部接口统一使用 `/api/v1` 前缀，OpenAPI 事实来源为 `docs/document/openapi/openapi.yaml`。

| 路由 | 目标服务 | 说明 |
| --- | --- | --- |
| `/api/v1/auth/**` | Auth Service | 登录、刷新、登出、当前用户、OAuth 占位路径 |
| `/api/v1/chat` | Chat-BFF | SSE 流式问答 |
| `/api/v1/chat/completions` | Chat-BFF | 非流式问答 |
| `/api/v1/conversations/**` | Chat-BFF | 会话与消息 |
| `/api/v1/knowledge-bases/**` | Chat-BFF / Ingestion-Orch | 知识库和文档元数据走 Chat-BFF；上传路径优先命中 Ingestion-Orch |
| `/api/v1/knowledge-bases/{kbId}/documents/upload` | Ingestion-Orch | 文档上传和入库任务创建 |
| `/api/v1/ingestion/tasks/**` | Ingestion-Orch | 入库任务列表、详情、取消 |
| `/api/v1/feedback` | Chat-BFF | 用户反馈 |
| `/api/v1/audit-logs` | Chat-BFF | 审计日志查询 |

路由约束：

- 上传路径必须优先命中 Ingestion-Orch，不能被知识库 CRUD 路由误吸收。
- `/api/ingestion/**` 不作为当前主路径。
- Gateway 中 ingestion 限流规则应优先于知识库 CRUD 规则。
- Chat submit 和 Chat completions 应独立于普通 CRUD QPS 策略。

## 7. 内部协议

### 7.1 gRPC / Protobuf

共享 proto 文件：`docs/proto/rag.proto`  
Java 生成包名：`org.nageoffer.corpmind.proto.rag.v1`

当前保留的 gRPC 服务：

| 服务 | RPC | 使用方 |
| --- | --- | --- |
| `AuthService` | `IntrospectAccessToken` | Gateway 调用 Auth 做 Access Token 内省 |
| `AgentRuntimeService` | `StreamChat`、`CompleteChat`、`GetSession`、`DeleteSession` | Chat-BFF 调用 Agent-Runtime |
| `RetrievalService` | `Search` | Agent-Runtime 调用 Retrieval-Svc 的目标契约 |

说明：

- Java 模块通过 `protobuf-maven-plugin` 从 `rag.proto` 生成代码，不是独立 Maven 依赖。
- Python 服务提供 `codegen_proto.ps1`，后续可对齐 gRPC 服务端 / 客户端生成。
- 当前 Ingestion-Orch 与 Ingestion-Worker 之间使用 HTTP + Redis Stream，不新增 Ingestion gRPC 服务定义。

### 7.2 可信 Header

Gateway 在 Token 内省成功后向下游注入可信 Header。下游服务应只信任 Gateway 清洗和注入后的 Header，不信任外部客户端直传的同名身份字段。

建议标准字段：

- `X-CorpMind-Domain-Id`
- `X-CorpMind-User-Id`
- `X-CorpMind-Username`
- `X-CorpMind-Roles`
- `X-CorpMind-Trace-Id`
- `X-CorpMind-Request-Id`

### 7.3 Redis Stream 入库消息

Ingestion-Orch 投递给 Ingestion-Worker 的任务消息应保持稳定字段：

| 字段 | 说明 |
| --- | --- |
| `task_id` | 入库任务 ID |
| `domain_id` | 租户 / 域 ID |
| `kb_id` | 知识库 ID |
| `document_id` | 文档元数据 ID |
| `source_name` | 原始文件名 |
| `object_key` | MinIO 对象 Key |
| `document_type` | 文档类型 |
| `trace_id` | 链路追踪 ID |
| `created_at` | 任务创建时间 |

## 8. 认证与授权链路

```mermaid
sequenceDiagram
  autonumber
  participant C as Client
  participant G as Gateway
  participant A as Auth Service
  participant D as Downstream Service
  participant R as Redis
  participant P as PostgreSQL

  C->>G: 请求 /api/v1/** + Bearer Token
  G->>G: 清洗外部身份 Header
  G->>G: 判断公开路径 / OPTIONS
  G->>A: gRPC IntrospectAccessToken
  A->>R: 检查 jti 黑名单
  A->>P: 读取用户、角色、token_version
  A-->>G: active + AuthPrincipal
  G->>G: 路由级 RBAC、限流、并发控制
  G->>D: 注入可信 Header 后转发
  D-->>G: 业务响应
  G-->>C: 返回响应
```

认证设计要点：

- Access Token 是短期令牌，Refresh Token 采用 family 模型进行轮转和撤销。
- Gateway 不自行解析业务权限细节，而是依赖 Auth 输出标准主体，再做路由级粗粒度 RBAC。
- 下游服务只做资源级和业务级权限判断，不重复做入口认证。
- Redis 黑名单用于注销后阻断仍未过期的 Access Token。
- `token_version` 用于全局失效用户已签发令牌。

## 9. RAG 问答主链路

```mermaid
sequenceDiagram
  autonumber
  participant C as Client
  participant G as Gateway
  participant B as Chat-BFF
  participant A as Agent-Runtime
  participant R as Retrieval-Svc
  participant L as LLM-Router
  participant P as PostgreSQL

  C->>G: POST /api/v1/chat
  G->>B: 转发已认证请求
  B->>P: 创建 / 更新 session 与 conversation turn
  B->>A: gRPC StreamChat(ChatRequest)
  A-->>B: started / retrieval_start
  A->>R: Search(query, kb_ids, top_k, filters)
  R->>L: 可选 rewrite / rerank
  R-->>A: RetrievalResponse + chunks
  A->>L: Chat Completion / 工具型模型调用
  L-->>A: token / answer / usage
  A-->>B: token chunk / citation / done
  B->>P: 回写回答、引用、Token 用量、延迟和状态
  B-->>G: text/event-stream
  G-->>C: SSE 流式返回
```

问答链路分工：

- Chat-BFF 是前端协议和会话状态的权威服务。
- Agent-Runtime 是一次 AI 执行的编排服务。
- Retrieval-Svc 是召回、融合、重排服务。
- LLM-Router 是模型供应商和任务类型的统一适配层。
- PostgreSQL 保存会话、对话、反馈、审计和知识库元数据。

## 10. 文档入库主链路

```mermaid
sequenceDiagram
  autonumber
  participant C as Client
  participant G as Gateway
  participant O as Ingestion-Orch
  participant M as MinIO
  participant P as PostgreSQL
  participant S as Redis Stream
  participant W as Ingestion-Worker
  participant L as LLM-Router
  participant V as Vector DB
  participant X as Search Index

  C->>G: POST /api/v1/knowledge-bases/{kbId}/documents/upload
  G->>O: 转发已认证上传请求
  O->>P: 校验 knowledge_bases(domain_id, kb_id)
  O->>M: 写入原始文档对象
  O->>P: 创建 documents_meta
  O->>P: 创建 ingestion_tasks
  O->>S: XADD 入库任务消息
  O-->>G: 返回 task_id / document_id / PENDING
  G-->>C: 上传受理成功

  W->>S: 消费任务
  W->>M: 读取原始文件
  W->>W: 解析 / 清洗 / 切块
  W->>L: Embedding
  W->>V: upsert 向量
  W->>X: upsert 全文索引
  W->>P: 回写 documents_meta / ingestion_tasks 状态
```

入库状态建议：

| 状态 | 含义 |
| --- | --- |
| `PENDING` | 任务已创建，等待 Worker 消费 |
| `RUNNING` | Worker 已开始处理 |
| `SUCCEEDED` | 解析、切块、索引写入全部成功 |
| `FAILED` | 处理失败，需要记录失败分类和错误信息 |
| `CANCELLED` | 未开始任务被取消 |

取消规则：

- 仅 `PENDING` 任务允许取消。
- `RUNNING` 或终态任务不直接取消，应返回业务错误。
- 后续如需支持运行中取消，应引入 Worker 心跳、租约和中断点协议。

## 11. 数据架构

### 11.1 核心数据域

| 数据域 | 表 |
| --- | --- |
| 租户 / 用户 / 权限 | `tenants`、`users`、`roles`、`permissions`、`user_roles`、`role_permissions` |
| 认证 | `user_password_credentials`、`user_oauth_bindings`、`auth_refresh_token_families`、`auth_refresh_tokens` |
| 知识库与文档 | `knowledge_bases`、`documents_meta` |
| 会话与问答 | `sessions`、`conversations` |
| 反馈与审计 | `feedback`、`audit_logs` |
| 入库任务 | `ingestion_tasks` |
| Outbox | `t_outbox_event` |
| 评测 | `eval_results` |

### 11.2 多租户隔离

`domain_id` 是底层强约束，不应被当成可选字段。业务服务读写核心表时必须在当前用户上下文中明确 `domain_id`，数据库层通过 RLS 策略强制隔离。

PostgreSQL RLS 约束：

- 使用 `app_current_domain_id()` 从 `current_setting('app.domain_id', true)` 获取当前域。
- 核心表启用 `ENABLE ROW LEVEL SECURITY` 和 `FORCE ROW LEVEL SECURITY`。
- 每张核心表通过 `USING (domain_id = app_current_domain_id())` 和 `WITH CHECK` 保护读写。

服务实现约束：

- Java 控制面服务在数据库事务内设置当前 `domain_id`。
- 不允许跨租户查询绕过 RLS。
- 对异步任务，消息体必须包含 `domain_id`，Worker 回写时也必须携带。

### 11.3 存储职责

| 存储 | 职责 |
| --- | --- |
| PostgreSQL | 权威业务元数据、认证数据、会话对话、任务状态、审计反馈、RLS 隔离 |
| Redis | Gateway 限流、访问令牌黑名单、权限缓存失效通知、Redis Stream 入库任务 |
| MinIO | 原始上传文件和后续可选的解析中间产物 |
| Vector DB | 文档 chunk 向量索引 |
| OpenSearch / Search | 关键词检索、BM25、过滤查询 |

## 12. 部署拓扑建议

```mermaid
flowchart TB
  subgraph ZoneA["应用服务区"]
    LB["L7 Load Balancer / Ingress"]
    GW1["Gateway Pod xN"]
    Auth1["Auth Pod xN"]
    BFF1["Chat-BFF Pod xN"]
    Orch1["Ingestion-Orch Pod xN"]
  end

  subgraph ZoneB["AI 数据面服务区"]
    Agent1["Agent-Runtime Pod xN"]
    Retrieval1["Retrieval-Svc Pod xN"]
    Router1["LLM-Router Pod xN"]
    Worker1["Ingestion-Worker Pod xN"]
  end

  subgraph ZoneC["有状态基础设施区"]
    PG1[("PostgreSQL Primary")]
    PGR[("PostgreSQL Replica")]
    Redis1[("Redis Cluster")]
    MinIO1[("MinIO Cluster")]
    Vector1[("Vector DB Cluster")]
    Search1[("Search Cluster")]
    Nacos1["Nacos Cluster"]
  end

  subgraph ZoneD["可观测与运维区"]
    Metrics["Prometheus / Metrics"]
    Logs["Log Pipeline"]
    Trace["Tracing"]
    Alert["Alertmanager"]
  end

  LB --> GW1
  GW1 --> Auth1
  GW1 --> BFF1
  GW1 --> Orch1
  BFF1 --> Agent1
  Agent1 --> Retrieval1
  Agent1 --> Router1
  Retrieval1 --> Router1
  Orch1 --> Redis1
  Redis1 --> Worker1
  Worker1 --> Router1

  Auth1 --> PG1
  BFF1 --> PG1
  Orch1 --> PG1
  Worker1 --> PG1
  PG1 --> PGR

  Orch1 --> MinIO1
  Worker1 --> MinIO1
  Worker1 --> Vector1
  Worker1 --> Search1
  Retrieval1 --> Vector1
  Retrieval1 --> Search1

  GW1 -.-> Nacos1
  Auth1 -.-> Nacos1
  BFF1 -.-> Nacos1
  Orch1 -.-> Nacos1

  GW1 -.-> Metrics
  Auth1 -.-> Metrics
  BFF1 -.-> Metrics
  Orch1 -.-> Metrics
  Agent1 -.-> Metrics
  Retrieval1 -.-> Metrics
  Router1 -.-> Metrics
  Worker1 -.-> Metrics

  Metrics --> Alert
  Logs --> Alert
  Trace --> Alert
```

部署原则：

- Gateway、Auth、Chat-BFF、Ingestion-Orch 可水平扩容。
- Agent-Runtime 和 Retrieval-Svc 按问答 QPS 扩容。
- LLM-Router 按模型 Provider 限额、延迟和成本策略扩容。
- Ingestion-Worker 按入库吞吐和文档大小扩容，与在线问答链路隔离。
- PostgreSQL、Redis、MinIO、Vector DB、Search 属于有状态基础设施，应独立治理备份、容量和高可用。

## 13. 可观测性与治理

### 13.1 Trace

推荐在 Gateway 生成或透传全链路 `trace_id`，并在可信 Header、gRPC `RequestContext.TraceContext`、Redis Stream 消息中持续传递。

关键 Trace 点：

- Gateway 入站、内省、RBAC、限流、路由转发。
- Auth 登录、刷新、黑名单检查、内省。
- Chat-BFF 会话创建、Agent 调用、SSE 输出、对话回写。
- Agent-Runtime 检索、生成、流式事件。
- Retrieval-Svc rewrite、召回、融合、rerank。
- LLM-Router Provider 选择、模型调用、Token 用量。
- Ingestion-Orch 上传、对象写入、任务写入、Stream 投递。
- Ingestion-Worker 消费、解析、Embedding、索引写入、状态回写。

### 13.2 Metrics

建议指标：

| 类型 | 指标 |
| --- | --- |
| 网关 | 请求量、状态码、限流次数、并发拒绝次数、内省耗时、路由耗时 |
| 认证 | 登录成功 / 失败、刷新成功 / 失败、黑名单命中、内省延迟 |
| 问答 | 首 token 延迟、总延迟、检索耗时、生成耗时、Token 输入 / 输出、SSE 中断率 |
| 检索 | 召回数量、命中分数、rerank 耗时、空召回率、阈值过滤率 |
| 入库 | 上传大小、任务等待时长、处理时长、成功率、失败分类、重试次数 |
| 基础设施 | PostgreSQL 慢查询、Redis Stream 堆积、MinIO 错误率、向量库写入 / 查询延迟 |

### 13.3 日志

日志应包含：

- `trace_id`
- `request_id`
- `domain_id`
- `user_id`
- `service`
- `route`
- `status`
- `latency_ms`
- 错误码和错误分类

敏感信息约束：

- 不记录明文 Access Token、Refresh Token、密码、OAuth code。
- 不在普通日志中记录完整上传文档内容。
- 问答内容日志应按企业合规要求做脱敏、采样或关闭。

## 14. 安全设计

| 安全点 | 设计 |
| --- | --- |
| 入口认证 | Gateway 统一处理 Bearer Token 和公开路径 |
| Token 内省 | Gateway 通过 Auth gRPC 内省，不在各下游重复解析 |
| Header 可信边界 | Gateway 清洗外部身份 Header 后重新注入 |
| 路由级权限 | Gateway 基于角色做粗粒度 RBAC |
| 资源级权限 | 下游业务服务结合 `domain_id`、资源归属和角色判断 |
| 多租户隔离 | PostgreSQL RLS + 服务事务上下文 |
| Token 生命周期 | Access Token 短期有效，Refresh Token family 轮转，可撤销 |
| 注销阻断 | Redis `jti` 黑名单 |
| 文件安全 | Ingestion-Orch 做类型、大小、知识库归属校验；Worker 后续应补病毒扫描和内容安全 |
| 模型安全 | LLM-Router 统一 Provider 访问，便于限额、审计和脱敏 |

## 15. 高可用与降级

建议策略：

- Gateway：多实例部署，Redis 限流失败时采用可配置的 fail-open / fail-closed 策略。
- Auth：gRPC 内省应设置短超时；Auth 不可用时受保护接口默认拒绝，公开接口不受影响。
- Chat-BFF：SSE 链路应处理客户端断连、Agent 超时和回写失败。
- Agent-Runtime：Retrieval 或 LLM 超时应返回结构化错误事件，避免 SSE 无结束。
- Retrieval-Svc：向量检索失败时可降级关键词检索；rerank 失败时可返回融合分数排序结果。
- LLM-Router：Provider 失败时可按策略切换备用 Provider 或返回可重试错误。
- Ingestion-Orch：对象存储写入和数据库任务创建需要清晰补偿策略。
- Ingestion-Worker：任务处理需要幂等 upsert、失败分类、重试次数和死信队列。

## 16. 当前实现完成度

### 16.1 相对完整

- Java 基础框架层：`convention / web / user / data / observability / idempotency / outbox / gray`。
- Gateway 入口治理主链路：公开路径放行、Header 清洗、gRPC introspection、路由级 RBAC、限流、聊天并发控制、灰度路由。
- Auth Service 最小认证闭环：登录、刷新、登出、`/me`、JWT、Refresh Token、黑名单、gRPC introspection、数据库访问。
- Chat-BFF 的会话、对话、知识库展示、反馈、审计和 Agent-Runtime gRPC 适配已有明确落点。
- Ingestion-Orch 的单文件上传受理、任务创建、任务查询、取消和 Redis Stream 投递已有落点。

### 16.2 最小闭环但未完整生产化

- Auth 当前默认单租户起步，`domain_id = 1` 仍是 MVP 假设之一。
- OAuth 路径是未启用占位，不接真实第三方 Provider。
- PostgreSQL + Redis 真实集成测试仍需补齐。
- Agent-Runtime 默认可走 stub Retrieval / LLM Gateway。
- Retrieval-Svc rewrite / rerank 仍有 stub 实现。
- LLM-Router provider 抽象具备，但执行层仍偏 mock / deterministic provider。

### 16.3 明显待补齐

- Ingestion-Worker 真实 Redis Stream 消费、MinIO 读取、真实解析和索引写入。
- Vector DB / Search 与 Retrieval-Svc 的真实集成。
- LLM-Router 接入真实模型 Provider 的认证、限额、熔断、审计。
- 全链路 RAG 质量评测、召回评测和回答事实性评测。
- 生产级部署、备份、告警、容量规划和安全基线。

## 17. 演进路线

### Phase 1：稳定控制面

- 固化 OpenAPI、Proto、Redis Stream 消息契约。
- 补齐 Gateway、Auth、Chat-BFF、Ingestion-Orch 的集成测试。
- 明确可信 Header 和 `domain_id` 事务上下文规范。
- 修正文档与代码不一致处。

### Phase 2：打通真实 AI 数据面

- Agent-Runtime 接入真实 Retrieval-Svc 和 LLM-Router。
- Retrieval-Svc 接入 Vector DB 与全文检索。
- LLM-Router 接入至少一个真实 Chat / Embedding Provider。
- Ingestion-Worker 接入真实消息消费、MinIO、Embedding 和索引写入。

### Phase 3：企业级治理

- 引入完整 Trace、Metrics、日志脱敏和告警。
- 引入任务死信、重试、补偿和人工干预后台。
- 引入模型成本、配额、供应商切换和降级策略。
- 引入 RAG 离线评测和在线反馈闭环。

### Phase 4：规模化与安全增强

- 支持多租户真实开通和租户级配置。
- 支持更细粒度资源权限、部门权限和知识库 ACL。
- 支持文档安全扫描、内容合规和敏感信息检测。
- 支持多环境发布、灰度策略、容量压测和灾备演练。

## 18. 架构结论

CorpMind 当前架构已经形成清晰的企业级微服务分层：Gateway 负责入口治理，Auth 负责认证和主体输出，Chat-BFF 负责前端协议与会话状态，Ingestion-Orch 负责上传受理和任务编排，Python AI 数据面负责 RAG 执行、检索、模型路由与文档处理。系统通过 OpenAPI、Proto、Redis Stream 和 `domain_id` 数据隔离约束连接各服务，具备继续向生产级 RAG 平台演进的结构基础。

后续建设重点不是继续扩大 Gateway 或 Chat-BFF 的职责，而是沿既有边界补齐真实 AI 数据面、存储集成、可观测性、测试和运维治理，使当前最小闭环逐步演进为稳定的企业内部知识中枢。
