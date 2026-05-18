# Agent Working Rules

## 删除限制

禁止批量删除文件或目录。

不要使用：

- `del /s`
- `rd /s`
- `rmdir /s`
- `Remove-Item -Recurse`
- `rm -rf`

需要删除文件时，只能一次删除一个明确路径的文件。

正确示例：

```powershell
Remove-Item "C:\path\to\file.txt"
```

如果需要批量删除文件，应停止操作，并让用户手动删除。

## 项目概览

`CorpMind` 是一个企业内部知识中枢 / 企业内部 RAG 智能问答系统仓库。

当前仓库采用分层混合架构：

- Java 控制面：统一入口、认证鉴权、BFF、入库任务编排
- Python AI 数据面：问答运行时、检索、模型路由、入库工作节点
- 数据与基础设施层：PostgreSQL、Redis、MinIO、Qdrant、消息流、可观测性

设计原则：

- `Gateway` 保持薄，只做入口治理，不做业务编排
- `Auth Service` 负责认证、RBAC、Token 生命周期
- `Chat-BFF` 承接前端协议、会话、SSE 和业务聚合
- `Ingestion-Orch` 负责任务受理与编排，不负责重计算
- Python 服务负责检索、推理、向量化、文档处理等 AI 数据面能力

## 仓库结构

### 顶层目录

- `frameworks`：Java 基础能力模块
- `service`：Java 控制面服务 + Python AI 服务
- `docs`：架构文档、OpenAPI、Proto
- `resources`：SQL 与资源文件

### frameworks

- `common`：预留公共模块，当前基本是占位
- `convention`：统一返回、异常、错误码、分页
- `user`：用户 / 租户上下文透传
- `web`：MVC / WebFlux 统一异常处理与响应封装
- `data`：基础实体、审计字段、MyBatis-Plus 支撑
- `observability`：请求元数据、Trace、指标封装
- `idempotency`：幂等注解、AOP、Redis 幂等仓储
- `outbox`：Outbox 事件持久化与发布
- `gray`：灰度配置与决策能力

### Java 控制面服务

- `service/corpmind-service-gateway`
  - 端口：`8080`
  - 职责：路由转发、Header 清洗、统一鉴权入口、路由级 RBAC、限流、聊天并发控制、灰度路由
- `service/corpmind-service-auth`
  - HTTP 端口：`8083`
  - gRPC 端口：`9083`，通过 Nacos metadata `grpc.port` 暴露
  - 职责：登录、刷新、登出、`/me`、Token introspection、RBAC、用户上下文
- `service/corpmind-service-chat-bff`
  - 端口：`8081`
  - 职责：会话、对话、知识库展示、反馈、历史记录、前端 SSE 输出
- `service/corpmind-service-ingestion-orch`
  - 端口：`8082`
  - 职责：文件上传受理、入库任务创建、状态查询、对象存储写入、任务投递

### Python AI 数据面服务

- `service/corpmind-service-agent-runtime`
  - 端口：`8091`
  - 职责：RAG 问答运行时、会话执行、SSE / 流式回答编排
- `service/corpmind-service-retrieval-svc`
  - 端口：`8090`
  - 职责：检索、重写、融合、重排
- `service/corpmind-service-llm-router`
  - 端口：`8092`
  - 职责：模型路由、补全、向量化、改写、重排
- `service/corpmind-service-ingestion-worker`
  - 端口：`8093`
  - 职责：文档解析、分块、向量化、索引写入、任务状态回写

## 关键调用链

### 认证链路

1. 客户端调用 `Gateway`
2. `/api/v1/auth/**` 由 `Gateway` 代理到 `Auth Service`
3. 其他受保护请求由 `Gateway` 提取 `Bearer Token`
4. `Gateway` 通过 Auth gRPC `IntrospectAccessToken` 获取标准化主体
5. `Gateway` 基于 `user_id / domain_id / roles / token_version / jti` 做路由级 RBAC
6. `Gateway` 注入可信 Header 后转发到下游服务

### 网关请求链路

1. Header 清洗
2. 公共路径 / `OPTIONS` 放行判定
3. Token introspection
4. 路由级 RBAC
5. QPS 限流
6. 聊天并发控制
7. 路由匹配
8. 灰度 URI 决策
9. 转发到下游服务

### RAG 主链路

`Client -> Gateway -> Chat-BFF -> Agent-Runtime -> Retrieval-Svc / LLM-Router`

### 入库主链路

`Client -> Gateway -> Ingestion-Orch -> MinIO / ingestion_tasks / Redis Stream(or MQ) -> Ingestion-Worker -> Vector DB / Search / 状态回写`

## 协议与数据

### 协议真相来源

优先按下面顺序判断仓库真实状态：

1. `pom.xml`
2. `frameworks/pom.xml`
3. `service/pom.xml`
4. `docs/openapi/openapi.yaml` 或 `docs/document/openapi/openapi.yaml`
5. `docs/proto/rag.proto`
6. `resources/sql/schema.sql`
7. 各服务 `application.yml` / `application.yaml`
8. Java `controller/service/mapper/filter/config`
9. Python `app/api`, `app/application`, `app/infrastructure`

### gRPC / Proto

- 共享 proto 文件：`docs/proto/rag.proto`
- Java 生成包名：`org.nageoffer.corpmind.proto.rag.v1`
- 该包不是独立 Maven 依赖，而是由各模块通过 `protobuf-maven-plugin` 从 `rag.proto` 生成
- Java 生成代码默认位于：
  - `target/generated-sources/protobuf/java`
  - `target/generated-sources/protobuf/grpc-java`

当前共享服务定义至少包括：

- `AuthService.IntrospectAccessToken`
- `AgentRuntimeService`
- `RetrievalService`

### 数据模型

`resources/sql/schema.sql` 当前包含的核心表包括：

- 租户 / 用户 / 角色 / 权限：`tenants`, `users`, `roles`, `permissions`, `user_roles`, `role_permissions`
- 知识库与文档：`knowledge_bases`, `documents_meta`
- 会话与对话：`sessions`, `conversations`
- 审计与反馈：`audit_logs`, `feedback`
- Outbox：`t_outbox_event`
- 入库任务：`ingestion_tasks`
- 评测：`eval_results`
- 认证：`user_password_credentials`, `user_oauth_bindings`, `auth_refresh_token_families`, `auth_refresh_tokens`

判断业务改动是否合理时，默认 `domain_id` 是底层强约束，不应当被当成可选字段。

## 各模块改动落点

### 改网关时

优先查看：

- `service/corpmind-service-gateway/src/main/resources/application.yaml`
- `security/filter`
- `security/client`
- `security/permission`
- `traffic/filter`
- `traffic/limiter`
- `traffic/concurrency`
- `route/config`
- `route/filter`
- `route/resolver`

适合放在网关的能力：

- 统一入口
- 认证校验
- Header 清洗与可信 Header 注入
- 路由级粗粒度 RBAC
- 限流 / 并发 / 灰度 / 路由转发

不适合放在网关的能力：

- 会话业务编排
- 资源级权限判断
- 检索策略
- LLM 调用策略
- 文档处理状态机

### 改认证时

优先查看：

- `service/corpmind-service-auth`
- `resources/sql/schema.sql`
- `docs/proto/rag.proto`
- `docs/document/openapi/openapi.yaml`

当前 `Auth Service` 已按轻量化 DDD 落了一版四层结构：

- `auth.interfaces`
  - REST Controller
  - gRPC Service
  - request DTO
- `auth.application`
  - `AuthApplicationService`
  - `TokenApplicationService`
  - command / dto
- `auth.domain`
  - `AuthUser`
  - `AccessTokenClaims`
  - `RefreshTokenFamily`
  - `RefreshTokenSession`
  - 仓储接口与领域服务
- `auth.infrastructure`
  - MyBatis Mapper / Entity / RepositoryImpl
  - JWT 编解码
  - Redis access token 黑名单
  - gRPC Server 生命周期
  - 配置类

认证相关变更通常同时影响：

- Auth REST 接口
- Auth gRPC introspection
- Gateway 鉴权链路
- Refresh Token / TokenVersion / 黑名单 / OAuth 状态

### 改聊天或前端协议时

优先查看：

- `service/corpmind-service-chat-bff`
- `docs/document/openapi/openapi.yaml`
- `docs/proto/rag.proto`

Chat-BFF 负责前端协议和会话，不负责真正的检索与模型推理细节。

### 改入库时

优先区分：

- `Ingestion-Orch`：受理、编排、状态、对象存储、任务投递
- `Ingestion-Worker`：解析、切块、向量化、索引写入

不要把重计算逻辑继续堆进 `Ingestion-Orch`。

### 改 RAG / 检索 / 模型时

优先区分：

- `Agent-Runtime`：问答编排
- `Retrieval-Svc`：检索实现
- `LLM-Router`：模型路由与 Provider 适配

不要把检索细节直接塞回 `Chat-BFF`。

## 构建与运行约束

### Maven

从仓库根目录 `D:\develop\CorpMind` 执行，不要默认在子模块目录单独跑。

常用命令：

- 构建单个 Java 服务并连带本地依赖：`mvn -pl service/corpmind-service-gateway -am compile`
- 安装单个 Java 服务及其本地依赖到本地仓库：`mvn -pl service/corpmind-service-gateway -am install -DskipTests`
- 全量安装：`mvn install -DskipTests`

原因：

- `service` 模块依赖 `frameworks` 里的本地 starter
- 直接在子模块目录执行 `mvn` 容易出现 `org.nageoffer.corpmind:*:1.0.0-SNAPSHOT absent`

### Proto 生成

如果 `org.nageoffer.corpmind.proto.*` 找不到：

1. 先从根目录执行带 `-am` 的 Maven 构建
2. 刷新 IDE Maven 项目
3. 确认 `target/generated-sources/protobuf/...` 被 IDE 标记为 generated sources

### Python 开发运行

当前脚本使用 `uvicorn`：

- `service/corpmind-service-agent-runtime/scripts/run_dev.ps1`
- `service/corpmind-service-retrieval-svc/scripts/run_dev.ps1`
- `service/corpmind-service-llm-router/scripts/run_dev.ps1`
- `service/corpmind-service-ingestion-worker/scripts/run_dev.ps1`

## 当前实现完成度

### 相对完整的部分

- Java 基础框架层：`convention / web / user / data / observability / idempotency / outbox / gray`
- `Gateway` 入口治理主链路：公开路径放行、Header 清洗、gRPC introspection、路由级 RBAC、限流、并发控制、灰度路由
- `Auth Service` 最小认证闭环：
  - `POST /api/v1/auth/login`
  - `POST /api/v1/auth/refresh`
  - `POST /api/v1/auth/logout`
  - `GET /api/v1/auth/me`
  - `AuthService.IntrospectAccessToken`
  - JWT access token 签发与解析
  - refresh token 哈希存储、轮转、family 撤销
  - Redis access token `jti` 黑名单
  - MyBatis 持久化访问 `users / user_password_credentials / roles / user_roles / auth_refresh_token_families / auth_refresh_tokens`
- `Chat-BFF`、`Ingestion-Orch` 的控制面职责划分已经明确

### 已完成但仍是“最小闭环”而非完整生产化的部分

- `Auth Service` 目前只实现密码登录主线，默认单租户起步，`domain_id = 1`
- OAuth 路径当前仅保留接口级“未启用”占位，不接真实第三方 Provider
- Auth 当前已有领域单测、应用编排单测、JWT 编解码单测，但 PostgreSQL + Redis 真实集成测试仍待补齐

### 仍明显带有 MVP / stub / mock 特征的部分

- `Agent-Runtime` 默认 `Retrieval` / `LLM Router` 依赖仍可走 stub
- `Retrieval-Svc` 的 rewrite / rerank client 当前仍有 stub 实现
- `LLM-Router` provider 抽象已具备，但执行层仍偏 mock / deterministic provider
- `Ingestion-Orch` 有明确职责和实体，但部分任务查询 / 上传链路仍偏占位
- `Ingestion-Worker` 有结构和配置，但真实消息消费与全链路落地仍需继续补齐

写方案、评审或实现时，不要把这些模块描述成“已经完整生产化”。

## 认证服务实施边界

针对 `service/corpmind-service-auth`，默认接受以下事实：

- 服务技术栈为 `Spring Boot + WebFlux + MyBatis + PostgreSQL + Redis + gRPC`
- 接口层可以是 reactive 适配，但应用层、领域层、仓储层当前按同步模型实现
- REST 与 gRPC 仅做协议适配，不承载业务规则
- 角色编码以数据库和网关兼容为准，当前默认使用大写角色码，如 `SYSTEM_ADMIN`、`USER`
- 认证改动若影响对外协议，应同步更新 `docs/document/openapi/openapi.yaml`
- 认证改动若影响网关内省契约，应同步检查 `docs/proto/rag.proto` 与 Gateway 的 `GrpcTokenIntrospectionClient`

## 工作建议

- 先判断问题属于哪一层：入口治理、认证、BFF、编排、检索、模型、入库、基础框架
- 先看 `pom / proto / schema / config`，再看具体实现
- 涉及跨服务改动时，优先检查：
  - OpenAPI
  - `rag.proto`
  - Header 约定
  - `domain_id` 约束
  - Redis / PostgreSQL / MinIO / Qdrant 的数据归属
- 如果 README、设计文档和代码不一致，以当前代码与配置为准，并顺手同步文档

`AGENTS.md` 应与仓库当前真实结构同步维护；当模块职责、端口、协议、完成度边界或主链路变化时，应优先更新这里。
