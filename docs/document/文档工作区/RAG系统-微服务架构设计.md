# RAG 系统微服务架构设计

## 1. 架构摘要

CorpMind 采用“Java 控制面 + Python AI 数据面 + 数据基础设施层”的分层架构。整体目标是让入口、业务编排、AI 推理、文档入库和数据存储边界清晰，避免 Gateway 或 BFF 承担不属于自己的复杂职责。

- Java 控制面：`Gateway`、`Auth Service`、`Chat-BFF`、`Ingestion-Orch`
- Python AI 数据面：`Agent-Runtime`、`Retrieval-Svc`、`LLM-Router`、`Ingestion-Worker`
- 数据与基础设施层：`PostgreSQL/MySQL`、`Redis`、`MinIO`、`Vector DB`、`OpenSearch/Elasticsearch`、`Redis Streams/RocketMQ`、`Prometheus/Grafana`、`Loki/ELK`

核心边界原则：

- `Gateway` 保持薄网关，只做认证校验、限流、灰度、路由、Header 透传、租户上下文注入和粗粒度权限，不做业务编排。
- 前端业务类接口统一走 `Client -> Gateway -> Chat-BFF`。
- 文件上传、文档解析任务创建、入库任务查询可以走 `Client -> Gateway -> Ingestion-Orch`。
- RAG 问答主链路由 `Chat-BFF -> Agent-Runtime -> Retrieval-Svc -> Vector DB / OpenSearch` 承接，Chat-BFF 不直接处理检索细节。
- 文档入库链路由 `Ingestion-Orch` 负责任务编排，`Ingestion-Worker` 负责解析、分块、embedding 和索引写入。
- `Nacos` 只承担 Java 控制面服务发现、配置中心、环境隔离和灰度基础能力，不是通信协议。

## 2. 服务职责边界

### 2.1 Gateway

- 模块：`service/corpmind-service-gateway`
- 默认端口：`8080`
- 角色：统一入口、JWT 校验、粗粒度鉴权、限流、灰度、路由转发、Header 透传、租户上下文注入、Trace 注入

Gateway 推荐路由口径：

| 请求类型 | 推荐链路 | 说明 |
|---|---|---|
| 登录、登出、Token 刷新、用户上下文 | `Client -> Gateway -> Auth Service` | Auth 仍是认证与 RBAC 主服务 |
| 聊天、会话、知识库展示、反馈、历史记录 | `Client -> Gateway -> Chat-BFF` | Chat-BFF 承接前端业务协议和会话状态 |
| 文件上传、文档解析任务创建、接入任务查询 | `Client -> Gateway -> Ingestion-Orch` | 大文件与入库任务不绕 Chat-BFF |

Gateway 不应承担：

- 业务流程编排
- 会话归属判断
- 知识库资源级权限判断
- 文档解析任务状态机
- RAG 检索策略
- LLM 调用策略

Gateway 可以做粗粒度权限，例如判断用户是否允许访问 `/api/v1/admin/**`。资源级权限必须由下游业务服务二次校验。

### 2.2 Auth Service

- 模块：`service/corpmind-service-auth`
- 默认 HTTP 端口：`8083`
- 默认 gRPC 端口：`9083`
- 角色：认证、Token、用户、角色、权限、RBAC 和用户上下文服务

Auth Service 职责：

- 登录 / 登出
- Token 签发 / 刷新
- 用户管理
- 角色管理
- 权限管理
- RBAC 权限校验
- Token introspection
- user-context 查询

对外 REST：

- `POST /api/v1/auth/login`
- `POST /api/v1/auth/refresh`
- `POST /api/v1/auth/logout`
- `GET /api/v1/auth/me`
- `GET /api/v1/auth/oauth/wechat/authorize-url`
- `GET /api/v1/auth/oauth/wechat/callback`

对内 gRPC：

- `AuthService.IntrospectAccessToken`

Auth 注册到 Nacos 时通过实例 metadata 暴露：

- `grpc.port=9083`

Gateway 到 Auth 的 Access Token introspection 链路保留为 gRPC：

- 先按 `service-id=corpmind-service-auth` 发现实例
- 再从实例 metadata 读取 `grpc.port`
- 若 metadata 缺失，则回退默认端口 `9083`

### 2.3 Chat-BFF

- 模块：`service/corpmind-service-chat-bff`
- 默认端口：`8081`
- 角色：前端业务协议适配、会话落库、SSE 输出、用户上下文承接、反馈与历史记录、Agent-Runtime 调用

Chat-BFF 面向前端承接：

- 会话创建、查询、删除
- 对话发送与 SSE 流式输出
- 知识库展示与文档元数据展示
- 用户反馈
- 历史记录
- 审计日志

Chat-BFF 不直接承接：

- 大文件传输
- 长时间文档解析
- 大量 chunk 数据传输
- 具体向量检索策略
- LLM Provider 路由策略

Chat-BFF 对下游调用边界：

- 对 `Agent-Runtime`：RAG 问答主链路调用，推荐 `gRPC + Protobuf`
- 对 `Ingestion-Orch`：仅控制面 OpenFeign 调用

`Chat-BFF -> Ingestion-Orch` 适合：

- 创建文档接入任务
- 查询接入任务状态
- 查询知识库文档列表
- 取消任务
- 知识库变更后的刷新通知

`Chat-BFF -> Ingestion-Orch` 不适合：

- 大文件传输
- 长时间文档解析
- 大量 chunk 数据传输
- 高频流式调用

### 2.4 Ingestion-Orch

- 模块：`service/corpmind-service-ingestion-orch`
- 默认端口：`8082`
- 角色：上传受理、入库任务编排、对象存储接入、任务状态管理、异步任务投递

Ingestion-Orch 职责：

- 接收上传任务
- 校验用户是否允许上传到目标知识库
- 保存原始文件到 `MinIO`
- 创建 `ingestion_task`
- 写入任务状态
- 投递 `Redis Streams / MQ` 消息
- 查询任务状态
- 取消任务

Ingestion-Orch 不负责：

- 文档深度解析
- chunk 切分
- embedding 计算
- 向量索引写入
- 全文索引写入

这些重任务交给 `Ingestion-Worker` 异步处理。

### 2.5 Ingestion-Worker

- 模块：`service/corpmind-service-ingestion-worker`
- 角色：异步消费入库任务，执行文档解析、分块、向量化和索引写入

Ingestion-Worker 职责：

- 从 `Redis Streams / MQ` 拉取任务
- 从 `MinIO` 下载原始文件
- 文档解析
- 文本清洗
- chunk 分块
- embedding
- 写入 `Vector DB`
- 写入 `OpenSearch / Elasticsearch`
- 回写任务状态

### 2.6 Agent-Runtime

- 模块：`service/corpmind-service-agent-runtime`
- 角色：RAG 问答运行时、上下文组装、工具调用编排、检索调用、LLM 调用、流式响应生成

Agent-Runtime 职责：

- 接收 Chat-BFF 的问答请求
- 读取运行时上下文，可使用 `Redis` 缓存短期上下文
- 调用 `Retrieval-Svc` 获取候选上下文
- 组织 Prompt / Tool / Memory
- 调用 `LLM-Router`
- 返回流式或非流式回答结果

### 2.7 Retrieval-Svc

- 模块：`service/corpmind-service-retrieval-svc`
- 角色：统一检索服务，屏蔽向量库、全文检索和混合检索实现差异

Retrieval-Svc 职责：

- 查询 `Vector DB`
- 查询 `OpenSearch / Elasticsearch`
- 混合检索
- rerank 前后的检索结果组织
- 返回 Agent-Runtime 可消费的上下文片段

Chat-BFF 不直接调用 Retrieval-Svc，避免前端 BFF 层感知 RAG 检索细节。

### 2.8 LLM-Router

- 模块：`service/corpmind-service-llm-router`
- 角色：统一 LLM Provider 适配、模型路由、降级、限流和成本控制

LLM-Router 对接：

- OpenAI
- Qwen
- DeepSeek
- Local Model

`Agent-Runtime -> LLM-Router` 推荐明确协议：

- 当前阶段：`HTTP` 优先，便于调试和快速落地
- 后续优化：可替换为 `gRPC + Protobuf`

不建议长期使用泛化的 `service call` 表述，文档中应明确协议选择和演进方向。

## 3. 权限与 Header 传递

推荐权限链路：

```text
Client
  -> Gateway
      1. 校验 JWT
      2. 提取 userId / domainId / roleCodes
      3. 注入请求头
         X-User-Id
         X-Domain-Id
         X-Role-Codes
         X-Trace-Id
  -> 下游服务
      4. 下游服务做业务级权限校验
```

Gateway 只做粗粒度权限控制，例如：

- 用户是否已登录
- Token 是否有效
- 用户是否允许访问 `/api/v1/admin/**`
- 当前租户是否允许访问该网关路由

业务服务必须做资源级权限校验：

| 服务 | 必须校验的业务权限 |
|---|---|
| Chat-BFF | 用户能否访问当前 session |
| Chat-BFF | 用户能否查看当前 kbId |
| Chat-BFF | 用户是否属于当前 domainId |
| Ingestion-Orch | 用户能否上传到目标知识库 |
| Ingestion-Orch | 用户能否查询或取消目标 ingestion task |
| Agent-Runtime | 用户上下文是否允许使用目标知识库参与问答 |
| Retrieval-Svc | 检索范围是否受 domainId / kbId 限制 |

结论：Gateway 不能替代业务服务内的权限判断。RBAC 归 Auth 管，资源级权限归各业务服务二次校验。

## 4. 服务间协议矩阵

| 来源 -> 目标 | 发现方式 | 通信协议 | 说明 |
|---|---|---|---|
| Client -> Gateway | DNS / 固定入口 | HTTP / HTTPS / SSE | 前端统一入口 |
| Gateway -> Auth Service | Nacos | HTTP 代理 / gRPC | Auth REST 代理；Token introspection 走 gRPC |
| Gateway -> Chat-BFF | Nacos | HTTP / SSE | 聊天、会话、知识库展示、反馈、历史记录 |
| Gateway -> Ingestion-Orch | Nacos | HTTP | 文件上传、解析任务创建、接入任务查询 |
| Chat-BFF -> Ingestion-Orch | Nacos | OpenFeign | 只做控制面调用，不传大文件和大量 chunk |
| Chat-BFF -> Agent-Runtime | 显式配置 | gRPC + Protobuf | RAG 问答主链路入口 |
| Agent-Runtime -> Retrieval-Svc | 显式配置 | gRPC + Protobuf | Python AI 内部检索调用 |
| Agent-Runtime -> LLM-Router | 显式配置 | HTTP / gRPC | 当前优先 HTTP，后续可替换为 gRPC |
| Ingestion-Orch -> MinIO | 显式配置 | S3-compatible HTTP API | 保存原始文件 |
| Ingestion-Orch -> Ingestion-Worker | Redis Streams / MQ | 异步消息 | 投递入库任务 |
| Ingestion-Worker -> MinIO | 显式配置 | S3-compatible HTTP API | 下载原始文件 |
| Ingestion-Worker -> Vector DB | 显式配置 | SDK / HTTP / gRPC | 写入向量索引 |
| Ingestion-Worker -> OpenSearch | 显式配置 | HTTP | 写入全文索引 |
| Retrieval-Svc -> Vector DB | 显式配置 | SDK / HTTP / gRPC | 向量检索 |
| Retrieval-Svc -> OpenSearch | 显式配置 | HTTP | 全文检索 |

重点说明：

- `Nacos` 不是通信协议，只负责服务发现与配置管理。
- `Chat-BFF -> Ingestion-Orch` 使用 OpenFeign，但仅限控制面。
- `Agent-Runtime -> LLM-Router` 不再写成泛化 `service call`，当前按 `HTTP / gRPC` 描述。
- Python AI 服务当前不强行描述为已接入 Nacos，避免文档和实现不一致。

## 5. 数据与基础设施层

RAG 系统必须明确数据放在哪里，否则服务调用图无法支撑生产级评审。

| 组件 | 主要用途 | 典型访问方 |
|---|---|---|
| `PostgreSQL / MySQL` | 用户、角色、权限、知识库、文档元数据、会话、反馈、入库任务状态 | Auth、Chat-BFF、Ingestion-Orch |
| `Redis` | 会话短期上下文、限流、缓存、并发控制、运行时状态 | Gateway、Chat-BFF、Agent-Runtime |
| `Redis Streams / RocketMQ` | 入库异步任务投递 | Ingestion-Orch、Ingestion-Worker |
| `MinIO` | 原始文件与解析中间产物对象存储 | Ingestion-Orch、Ingestion-Worker、Chat-BFF |
| `Vector DB` | 向量索引，示例：Milvus / pgvector | Ingestion-Worker、Retrieval-Svc |
| `OpenSearch / Elasticsearch` | 全文索引、关键词检索、混合检索 | Ingestion-Worker、Retrieval-Svc |
| `Prometheus + Grafana` | 指标采集、监控看板、告警 | Gateway、Java 服务、Python 服务 |
| `Loki / ELK` | 日志采集、检索、排障 | Gateway、Java 服务、Python 服务 |

推荐数据归属：

- Auth 数据：用户、角色、权限、Token 相关状态，落 `PostgreSQL / MySQL`
- Chat-BFF 数据：会话、消息、反馈、审计日志、知识库展示元数据，落 `PostgreSQL / MySQL`
- Ingestion-Orch 数据：`ingestion_task`、上传记录、任务状态，落 `PostgreSQL / MySQL`
- 原始文件：落 `MinIO`
- 向量：落 `Vector DB`
- 全文索引：落 `OpenSearch / Elasticsearch`
- 短期运行时上下文：落 `Redis`

## 6. 入库异步链路

推荐文档入库链路：

```text
Client
  -> Gateway
  -> Ingestion-Orch
  -> MinIO 保存原始文件
  -> PostgreSQL/MySQL 创建 ingestion_task
  -> Redis Streams / MQ 投递任务
  -> Ingestion-Worker
  -> MinIO 下载原始文件
  -> 文档解析 / Chunk / Embedding
  -> Vector DB
  -> OpenSearch / Elasticsearch
  -> PostgreSQL/MySQL 更新任务状态
```

该链路的关键点：

- 文件内容不要塞进数据库。
- 大文件不要通过 `Chat-BFF -> Ingestion-Orch` 传输。
- 服务之间不要同步传大量文档内容或 chunk。
- 文档解析、向量化、索引写入必须异步化。
- Ingestion-Orch 负责状态机与任务投递，Ingestion-Worker 负责重计算。

## 7. 服务发现与配置

Java 控制面服务统一接入 Nacos：

- `Gateway`
- `Auth Service`
- `Chat-BFF`
- `Ingestion-Orch`

Java 侧统一使用：

- `spring-cloud-starter-alibaba-nacos-discovery`
- `spring-cloud-starter-alibaba-nacos-config`
- `spring-cloud-starter-loadbalancer`
- `spring-cloud-starter-openfeign`，仅 Chat-BFF 对 Ingestion-Orch 等 Java 内部调用需要

统一环境变量：

- `NACOS_SERVER_ADDR`
- `NACOS_NAMESPACE`
- `NACOS_GROUP`

Python AI 服务发现状态：

- `Agent-Runtime`
- `Retrieval-Svc`
- `LLM-Router`
- `Ingestion-Worker`

当前阶段建议按“显式配置 / 固定地址”描述，不在架构图里强行画成已注册到 Nacos。后续可以统一纳入：

- Nacos
- Kubernetes Service Discovery
- Consul
- 其他服务发现方案

文档表述原则：

- 已实现的 Java 控制面 Nacos 接入可以明确写成当前能力。
- Python AI 面如果尚未完成注册发现，不应写成已全量接入 Nacos。
- “服务发现”和“通信协议”必须分开描述。

## 8. gRPC / Proto 契约

共享协议文件：

- `docs/proto/rag.proto`

该文件是跨服务共享契约，而不是 Chat-BFF 私有协议。

Java 生成包名：

- `org.nageoffer.corpmind.proto.rag.v1`

协议归属：

- `AuthService`：Java 控制面内部 gRPC，用于 Token introspection
- `AgentRuntimeService`：Chat-BFF 到 Agent-Runtime 的核心问答契约
- `RetrievalService`：Agent-Runtime 到 Retrieval-Svc 的检索契约

当前真实状态应按以下口径描述：

- Java 侧 proto import 已对齐到共享包名。
- `rag.proto` 已成为当前 Java 代码的统一契约来源。
- Python 服务端实现与全链路联调仍需要按实际进度补齐。

不能把当前状态描述成“Java 与 Python gRPC 已经全链路落地并联通”。

## 9. 拓扑图

```mermaid
flowchart LR
    Client["Client / Frontend"] --> GW["Spring Cloud Gateway"]

    subgraph JavaPlane["Java 控制面"]
        GW
        AUTH["Auth Service<br/>认证 / RBAC / Token"]
        BFF["Chat-BFF<br/>会话 / SSE / 反馈 / 历史"]
        ORCH["Ingestion-Orch<br/>上传 / 任务编排 / 状态"]
    end

    subgraph PythonPlane["Python AI 数据面"]
        AR["Agent-Runtime<br/>RAG 运行时"]
        RET["Retrieval-Svc<br/>混合检索"]
        LLM["LLM-Router<br/>模型路由"]
        WORKER["Ingestion-Worker<br/>解析 / Chunk / Embedding"]
    end

    subgraph DataInfra["数据与基础设施层"]
        DB["PostgreSQL / MySQL"]
        REDIS["Redis"]
        MQ["Redis Streams / RocketMQ"]
        MINIO["MinIO"]
        VDB["Vector DB<br/>Milvus / pgvector"]
        SEARCH["OpenSearch / Elasticsearch"]
        OBS["Prometheus / Grafana<br/>Loki / ELK"]
    end

    subgraph Discovery["服务发现与配置"]
        NACOS["Nacos<br/>Java 控制面注册 / 配置"]
    end

    GW -->|lb:// + HTTP| AUTH
    GW -->|lb:// + HTTP/SSE| BFF
    GW -->|lb:// + HTTP| ORCH
    GW -->|gRPC introspection| AUTH

    BFF -->|gRPC + Protobuf| AR
    BFF -->|OpenFeign 控制面| ORCH
    AR -->|gRPC + Protobuf| RET
    AR -->|HTTP 优先 / 后续 gRPC| LLM

    ORCH -->|保存原始文件| MINIO
    ORCH -->|创建 / 更新任务| DB
    ORCH -->|投递任务| MQ
    MQ -->|异步消费| WORKER
    WORKER -->|下载原始文件| MINIO
    WORKER -->|写入向量| VDB
    WORKER -->|写入全文索引| SEARCH
    WORKER -->|回写任务状态| DB

    AUTH -->|用户 / 角色 / 权限| DB
    BFF -->|会话 / 反馈 / 知识库元数据| DB
    AR -->|运行时上下文| REDIS
    RET -->|向量检索| VDB
    RET -->|全文检索| SEARCH

    JavaPlane -.注册 / 配置.-> NACOS
    JavaPlane -.指标 / 日志.-> OBS
    PythonPlane -.指标 / 日志.-> OBS
```

## 10. 当前实现边界

### 已完成或已有明确实现基础

- Java 控制面 4 个服务已统一接入 Nacos 注册中心 / 配置中心。
- Gateway 通过 `lb://` 路由连接 Auth、Chat-BFF、Ingestion-Orch。
- Gateway 不再承载本地 Auth 主业务，只保留入口代理和 gRPC Token introspection。
- Auth gRPC 端口通过 `Nacos metadata.grpc.port` 暴露。
- Chat-BFF 已按 `interfaces/rest`、`application`、`domain`、`infrastructure/persistence`、`infrastructure/grpc` 分层重建，承接 `/api/v1/chat`、`/api/v1/chat/completions`、`/api/v1/conversations/**`、`/api/v1/knowledge-bases/**`、`/api/v1/feedback`、`/api/v1/audit-logs`。
- Chat-BFF 通过 `docs/proto/rag.proto` 生成的 `AgentRuntimeService` gRPC 客户端调用 Agent-Runtime，SSE 事件固定为 `start`、`token`、`citation`、`tool_call`、`tool_result`、`done`、`error`。
- Chat-BFF 使用 `knowledge_bases`、`documents_meta`、`sessions`、`conversations`、`feedback`、`audit_logs` 现有表；删除类操作按状态软删除，不新增迁移。
- Gateway 已同步 Chat-BFF 路由、CRUD 限流以及 `/api/v1/chat`、`/api/v1/chat/completions` 的 chat QPS / 并发控制。
- `docs/proto/rag.proto` 已切到共享公共包名，并追加 Chat-BFF 所需的 `turn_id` 与显式 stream start 事件字段。
- Ingestion-Orch 已具备 MinIO 配置、任务实体与 Redis Streams 投递抽象基础。

### 当前差距

- Python `Agent-Runtime` 的 gRPC server 仍需补齐，当前 Java Chat-BFF 已完成客户端与契约侧实现，但不能描述为端到端 gRPC 已联通。
- Python `Retrieval-Svc` 的 gRPC server 与全链路联调仍需按实际进度补齐。
- Ingestion-Orch 的上传、建任务、查任务与 Worker 消费语义仍有继续完善空间。
- Ingestion-Worker 的文档解析、chunk、embedding、向量库写入、OpenSearch 写入需要继续落地。
- Python AI 面最终服务发现方案尚未统一，当前文档按显式配置 / 固定地址描述。
- 监控、日志、Trace 链路需要后续在部署与运行时配置中补齐。

## 11. 结论

优化后的架构边界是：

- Gateway 保持薄，不做业务编排。
- RBAC 归 Auth Service，资源级权限由各业务服务二次校验。
- Chat-BFF 负责前端业务协议、会话、SSE 和 Agent-Runtime 调用，不直接处理检索细节。
- Ingestion-Orch 负责入库任务编排，Ingestion-Worker 负责解析、分块、embedding 和索引写入。
- 原始文件进入 MinIO，任务状态进入关系型数据库，向量进入 Vector DB，全文索引进入 OpenSearch / Elasticsearch。
- Java 控制面接入 Nacos；Python AI 面当前按显式配置描述，后续再统一服务发现。
- `Agent-Runtime -> LLM-Router` 明确为 HTTP / gRPC，当前优先 HTTP，后续可演进为 gRPC。

这份文档描述的是“推荐生产级目标架构 + 当前仓库真实实现边界”，不把尚未完成的 Python 服务发现、gRPC server 或入库 Worker 全链路提前写成已完成能力。
