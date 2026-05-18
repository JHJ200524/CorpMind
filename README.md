# CorpMind

CorpMind 是一个企业内部知识中枢 / 企业内部 RAG 智能问答系统仓库。当前代码基线采用 Java 控制面 + Python 数据面的混合架构，覆盖认证、知识库、文档入库、会话、多轮对话、检索、模型路由、审计与反馈等核心能力。

## 模块结构

### 顶层工程

- `frameworks`
- `service`
- `docs`
- `resources`

### frameworks

- `common`
- `convention`
- `user`
- `web`
- `data`
- `observability`
- `idempotency`
- `outbox`
- `gray`

### Java 控制面服务

- `service/corpmind-service-gateway`：边缘网关，负责路由转发、统一鉴权入口、限流、Header 清洗、路由级 RBAC、聊天并发控制
- `service/corpmind-service-auth`：独立认证服务，负责密码登录、Refresh Token 轮转、企业微信 OAuth、Access Token introspection
- `service/corpmind-service-chat-bff`：知识库、文档、会话、对话、反馈、审计日志 BFF
- `service/corpmind-service-ingestion-orch`：文档上传与入库任务编排

### Python 数据面服务

- `service/corpmind-service-agent-runtime`
- `service/corpmind-service-retrieval-svc`
- `service/corpmind-service-llm-router`
- `service/corpmind-service-ingestion-worker`

## 当前架构

### 认证拆分后的边界

- 外部客户端仍然只访问 `Gateway`
- 外部认证入口保持 `Gateway -> /api/v1/auth/**`
- `Gateway` 不再承载本地认证业务处理，改为将 `/api/v1/auth/**` HTTP 代理到 `corpmind-service-auth`
- `Gateway` 的 `JwtAuthenticationWebFilter` 不再解析本地认证主数据，而是通过 Auth gRPC `IntrospectAccessToken` 获取标准化认证主体
- `Gateway` 继续保留路由转发、路由权限判定、Header 注入、限流和并发控制

### 认证链路

1. 客户端调用 `POST /api/v1/auth/login` 到 Gateway
2. Gateway 将请求转发到 Auth Service
3. Auth Service 使用 PostgreSQL + Redis 完成账号验证、Token 签发或 OAuth 回调处理
4. 客户端携带 Access Token 访问其他业务 API
5. Gateway 调用 Auth gRPC `IntrospectAccessToken`
6. Gateway 基于返回的 `user_id / domain_id / roles / token_version / jti` 做 RBAC，并向下游写入可信 Header

## 核心存储

- PostgreSQL：业务主数据、认证主数据、任务与会话数据
- Redis：网关限流、并发控制、OAuth state、Access Token 黑名单、TokenVersion 缓存、Refresh Token 旋转并发控制
- MinIO：文档对象存储
- Qdrant：预留向量存储，当前部分链路仍是 stub / 内存实现

## 认证相关数据模型

`resources/sql/schema.sql` 中当前包含以下认证表：

- `user_password_credentials`
- `user_oauth_bindings`
- `auth_refresh_token_families`
- `auth_refresh_tokens`

这些表全部带 `domain_id`，并启用 PostgreSQL RLS。

## 协议与事实来源

优先按下面顺序判断仓库真实状态：

1. 构建与模块边界
   - `pom.xml`
   - `frameworks/pom.xml`
   - `service/pom.xml`
2. 协议定义
   - `docs/document/openapi/openapi.yaml`
   - `docs/proto/rag.proto`
3. 数据模型
   - `resources/sql/schema.sql`
4. 运行配置
   - 各服务 `application.yml`
   - 各 Python 服务 `app/core/config.py`
5. 真实实现
   - Java `controller/service/mapper`
   - Python `app/api`, `app/application`, `app/infrastructure`

## 当前实现注意点

- 多租户 `domain_id` 是底层强约束，不是可选能力
- Chat-BFF 与 Python Agent Runtime 之间仍存在文档 / 协议 / 实现未完全对齐的风险
- Ingestion-Orch 仍偏 stub，上传、建任务、查任务未完全生产化
- Retrieval、LLM Router、Ingestion Worker 的底层实现仍带明显 MVP / mock 特征
- `AGENTS.md` 是当前仓库的结构化协作说明，应与本 README 同步维护
