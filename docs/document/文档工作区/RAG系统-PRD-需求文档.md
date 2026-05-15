# 企业内部 RAG 智能问答系统 — 产品需求文档 (PRD)

> **版本**: v1.0
> **目标用户**: 企业内部员工 / 实习生门面项目
> **技术定位**: 可展示微服务 + RAG 全链路能力的生产级 Demo



## 2. 业务需求总览

### 2.1 产品定位

企业内部知识库智能问答系统，支持员工上传文档、提问、获取带引用的回答，具备多租户隔离和权限控制。

### 2.2 用户故事

| 角色 | 用户故事 |
|------|----------|
| 普通员工 | 上传文档/链接 → 提问 → 获得带引用来源的回答 |
| 部门管理员 | 管理本部门知识库、配置分块策略、查看使用统计 |
| 系统管理员 | 管理租户、权限分配、系统监控、评测看板 |
|  |  |

### 2.3 核心业务流程

```
文档上传 → 格式解析 → 文本分块 → 向量化 → 存储索引
                                                        ↓
用户提问 → 权限校验 → 查询重写 → 多路召回 → 精排 → LLM 生成 → 流式返回
                                                        ↓
                                                   审计日志 + 反馈采集
                                                        ↓
                                                   离线评测 → 策略优化
```

---

## 3. 文档类型与格式

### 3.1 支持的文件格式

| 格式 | 解析方式 | 优先级 |
|------|----------|--------|
| .pdf | PyMuPDF / pdfplumber | P0 - 最常见 |
| .docx | python-docx | P0 |
| .pptx | python-pptx | P1 |
| .xlsx | openpyxl | P1 |
| .md | 原生解析 | P0 |
| .txt / .csv | 原生解析 | P0 |
| .html / .htm | BeautifulSoup | P1 |
| .png/.jpg (含文字) | OCR: PaddleOCR / Tesseract | P2 - 加分项 |
| 外部链接 / 飞书语雀 | Crawl4AI / 自定义爬虫 | P1 - 展示集成能力 |
| 代码仓库 (git clone) | 按扩展名分块 | P2 - 展示 Agent 能力 |

### 3.2 文档规模预估

| 指标 | 初始阶段 | 增长后 |
|------|----------|--------|
| 文档总数 | 500-2000 份 | 5000-20000 份 |
| 单文档最大 | 50MB PDF | 200MB |
| 总存储量 | ~2GB | ~50GB |
| 总向量数 | ~50 万条 | ~500 万条 |
| 租户数 | 1-3 | 10-50 |

---

## 4. QPS 预估与性能目标

### 4.1 QPS 分层预估

| 场景 | 日均调用 | 峰值 QPS | 说明 |
|------|---------|---------|------|
| 对话检索 | 1,000 | 8-12 | 上班时段集中提问 |
| 文档上传 | 200 | 2-3 | 批量导入场景 |
| 向量检索 | 2,000 | 15-20 | 每次对话触发多次 |
| LLM 生成 | 1,000 | 8-12 | 非流式等价 |
| 管理/查询操作 | 500 | 3-5 | 低优先级 |
| 总入口峰值 | - | 20-30 | 弹性扩展上限 |

### 4.2 性能目标

| 指标 | 目标值 | 说明 |
|------|--------|------|
| 对话首 Token 延迟 | < 2s | SSE 到第一个字流出 |
| 全量回答延迟 | < 8s (1k tokens) | 含检索 + 生成 |
| 文档上传到可检索 | < 60s | 含解析 + 分块 + 向量化 |
| 向量检索 P99 | < 300ms | 单路检索 |
| 系统可用性 | 99.5% | 非核心系统，允许维护窗口 |

> **面试话术**: 我们的 QPS 不高，但架构设计必须为未来 10x 增长做准备。选择微服务不是为了并发，而是为了清晰的职责边界和团队协作模型。

## 5. 功能需求清单

### 5.1 P0 — 核心功能（必须，展示 RAG 能力）

| 编号 | 功能 | 描述 | 技术亮点 |
|------|------|------|----------|
| F-01 | 多格式文档上传 | 拖拽上传 PDF/Word/PPT/Excel/MD/TXT | 异步任务队列处理 |
| F-02 | 智能分块 | 按段落/标题/Markdown 结构分块，可配置策略 | 语义分块 vs 固定窗口 |
| F-03 | 向量化入库 | 调用 Embedding 模型写入向量库 | 增量/全量索引 |
| F-04 | 混合检索 | 向量检索 + 关键词检索 (BM25) + RRF 融合 | 多路召回策略 |
| F-05 | 流式对话 | SSE 流式返回 LLM 生成结果 | WebFlux / FastAPI Stream |
| F-06 | 引用溯源 | 回答末尾标注来源文档 + 片段高亮 | 块级别引用 |
| F-07 | 知识库管理 | 创建/删除知识库，关联文档 | 基础 CRUD |
| F-08 | 多轮对话 | 基于历史上下文继续提问 | 会话管理 |

### 5.2 P1 — 增强功能（展示架构深度）

| 编号 | 功能 | 描述 | 技术亮点 |
|------|------|------|----------|
| F-09 | 多租户隔离 | 租户级知识库隔离 + 数据行级权限 | Schema-per-tenant / Row-Level Security |
| F-10 | 权限 RBAC | 管理员/编辑者/只读者三级角色 | Spring Security / Casbin |
| F-11 | 重排序 (Rerank) | cross-encoder 对召回结果精排 | BAAI BGE-Reranker |
| F-12 | 查询重写 | 对模糊/指代问题自动扩展 | LLM 小模型重写 |
| F-13 | 文档预览 | 在线预览 PDF/图片，高亮命中位置 | 前端展示 |
| F-14 | 反馈收集 | 赞/踩回答 + 人工修正建议 | 数据飞轮 |
| F-15 | 异步管道 | 文档上传后异步解析→分块→向量化→通知 | 消息队列解耦 |
| F-16 | 管理控制台 | 使用统计、文档列表、检索日志 | 运营后台 |

### 5.3 P2 — 锦上添花（展示思考深度）

| 编号 | 功能 | 描述 | 技术亮点 |
|------|------|------|----------|
| F-17 | Agent 工具调用 | Agent 调用内部 API/搜索/计算器 | Function Calling + MCP |
| F-18 | 离线评测 | RAGAS 指标 (Faithfulness/Relevancy) | 评测驱动优化 |
| F-19 | 关键词提炼 | 从文档自动提取标签/摘要 | NLP 预处理 |
| F-20 | 批量导入 | 目录 zip 批量上传 | 分布式任务 |
| F-21 | 基于文档的 Agent | Agent 读取文档后执行复杂任务 | LangGraph 状态机 |
| F-22 | LLM 动态路由 | 按问题类型路由到不同模型/策略 | 路由策略 |

---

## 6. 非功能需求

### 6.1 安全

| 需求 | 实现方式 |
|------|----------|
| 认证 | JWT + OAuth2 (企业微信登录) |
| 鉴权 | RBAC + 资源级权限校验 |
| 数据隔离 | 多租户 Row-Level Security |
| 审计日志 | 所有对话/操作全量记录 |
| API 防滥用 | 令牌桶限流 + 分级速率限制 |

### 6.2 可观测性

| 需求 | 实现方式 |
|------|----------|
| 日志 | ELK / Loki + Grafana 或 文件日志 |
| 指标 | Prometheus + Grafana (JVM/Python 指标) |
| 链路追踪 | 简单 Trace ID 串联 |
| 告警 | 基础健康检查 + 邮件通知 |

### 6.3 可扩展性

| 需求 | 策略 |
|------|------|
| 搜索扩展 | 向量库支持分布式部署 (Milvus/Qdrant) |
| 模型扩展 | Embedding 和 LLM 可插拔 |
| 存储扩展 | 对象存储支持 MinIO → S3 → OSS 迁移 |
| 解析扩展 | 实现 DocumentParser 接口即可新增格式 |

## 7. 技术选型建议（性价比版）

### 7.1 核心思路

```
        成本线 ──────┬────── 能力线
                    │
         单机 Docker Compose 部署
         代码接口保留微服务抽象
         中间件替换为轻量级方案
         云端只用量付费服务
```

### 7.2 详细选型表

| 组件 | 原架构 | 建议方案 | 理由 |
|------|--------|----------|------|
| 前端 | React | React (Vite + Ant Design) | 不变，生态丰富 |
| API 网关 | Edge-Gateway | Spring Cloud Gateway / Nginx 轻量网关 | 保留网关层展示 |
| BFF | Chat-BFF | 合入 Spring Boot 单体，包模块分离 | 减少一个容器 |
| Auth | Auth-RBAC | Spring Security + 独立 JWT 模块 | 保留权限抽象 |
| 编排 | Ingestion-Orch | 合入 BFF 或独立轻量服务 | 状态机逻辑简单 |
| Catalog | Knowledge-Catalog | 合入 BFF 或独立 Python 服务 | 配置下发非高频 |
| Agent 运行时 | Agent-Runtime | Python FastAPI 独立服务 | 展示 Agent 能力 |
| 检索服务 | Retrieval-Svc | Python FastAPI 独立服务 | 核心链路单独部署 |
| 重排序 | Embed-Rerank | 合入检索服务，仅额外接口 | 减少一个容器 |
| LLM 路由 | LLM-Router | Python 轻量模块，可选独立 | 按需拆分 |
| 入库 Worker | Ingestion-Worker | Python Celery Worker | 异步消费 |
| MCP Servers | MCP-Servers | Python 独立服务，按需启动 | 展示工具调用 |
| 评测 | Eval-Judge | Python 脚本/Celery 定时任务 | 无需常驻服务 |
| 消息队列 | Kafka | Redis Streams / RabbitMQ | Kafka 太重 |
| 向量库 | Milvus/Qdrant | Qdrant (Docker 单节点) | 资源占用小 |
| 对象存储 | MinIO | MinIO (Docker) | 不变，资源可控 |
| 缓存 | Redis | Redis (Docker) | 不变 |
| 关系库 | PostgreSQL | PostgreSQL (Docker) | 不变，RLS 是亮点 |
| LLM | vLLM/Ollama/Cloud | Ollama (本地量化) + OpenAI API (云端) | 灵活性 |
| Embedding | - | BAAI/bge-m3 (Ollama) + 云端备用 | 质量/成本平衡 |

### 7.3 合并后服务数

```

优化: 10 个服务 + 5 个中间件 = 15 个组件（减 37%）
      内存: 32GB+ → 12-16GB
      成本: ¥1500/月 → ¥100-300/月
      代码模块独立打包，不牺牲架构表达能力
```

### 7.4 架构图

```mermaid
flowchart TD
  subgraph Client["客户端"]
    WEB[React + Vite]
  end

  subgraph Gateway["网关层 - 1 Pod"]
    GW[Spring Cloud Gateway]
    AUTH[Spring Security / RBAC]
  end

  subgraph Backend["Java 后端 - 2 Pods"]
    BFF[Chat-BFF / SSE/审计/CRUD]
    ORCH[Ingestion-Orch / 状态机]
  end

  subgraph AI["Python AI - 3 Pods"]
    AGENT[Agent-Runtime / LangGraph]
    RET[Retrieval-Svc / 混合检索+Rerank]
    WORKER[Ingestion-Worker / Celery]
  end

  subgraph Infra["基础设施 - Docker Compose"]
    LLM[Ollama / qwen2:7b + bge-m3]
    PG[(PostgreSQL / RLS)]
    QDR[(Qdrant / 向量库)]
    RD[(Redis / 会话+Broker)]
    OBJ[MinIO / 源文件存储]
  end

  WEB --> GW
  GW --> BFF
  GW -.-> AUTH
  BFF <--> AGENT
  BFF --> PG
  AGENT --> RET
  RET --> QDR
  RET --> LLM
  AGENT --> LLM
  AGENT --> RD
  BFF --> ORCH
  ORCH --> OBJ
  ORCH --> RD
  RD --> WORKER
  WORKER --> QDR
  WORKER --> PG
  WORKER --> LLM
```

---

## 8. 部署架构建议

### 8.1 阶段一：MVP 单机演示（¥0-100/月）

```
一台 16GB 笔记本 + Docker Desktop
┌──────────────────────────────────────────────┐
│  Docker Compose                              │
│  ┌──────┐ ┌──────┐ ┌──────┐ ┌──────┐        │
│  │Java  │ │Python│ │Python│ │Python│         │
│  │BFF   │ │Agent │ │Retr. │ │Workr │         │
│  ├──────┤ ├──────┤ ├──────┤ ├──────┤         │
│  │PG    │ │Qdrant│ │Redis │ │MinIO │         │
│  └──────┘ └──────┘ └──────┘ └──────┘         │
│  ┌──────────────────────┐                    │
│  │  Ollama (qwen2:7b)   │  ← 本地推理        │
│  └──────────────────────┘                    │
├──────────────────────────────────────────────┤
│  前端: Vite dev server / Nginx               │
│  演示: localhost → 打开浏览器就能用           │
└──────────────────────────────────────────────┘

总内存占用 ≈ 12-14GB (含 Ollama)
```

### 8.2 阶段二：云端演示（¥100-300/月）

```
云服务器 (4C 16G ¥200/月)
  Docker Compose (同上, 减少 Ollama)
  LLM 调用走 OpenAI API / DeepSeek API (按量 ¥20)
```

### 8.3 阶段三：生产预备（¥500-800/月）

```
K8s 单节点
  Java/Python 服务各 2 副本
  Qdrant 分布式集群 (3节点)
  PostgreSQL + Redis Sentinel
  MinIO 分布式
  前端 CDN + Nginx 反向代理
  Prometheus + Grafana 监控
```

---

## 9. 成本估算

### 9.1 月度成本明细

| 项目 | 阶段一 (本地) | 阶段二 (轻量云) | 阶段三 (生产) |
|------|--------------|----------------|--------------|
| 云服务器 | ¥0 | ¥200 | ¥500 |
| LLM API | ¥0-20 | ¥30 | ¥100-300 |
| 对象存储 | ¥0 | ¥0 (MinIO 自建) | ¥0 (MinIO) |
| 向量库 | ¥0 (Docker) | ¥0 (Docker) | ¥0-200 (托管) |
| 域名/SSL | ¥0 | ¥0 (IP 访问) | ¥70/年 |
| 合计 | ¥0-20/月 | ¥230/月 | ¥700-1000/月 |

> **亮点**: 阶段一完全零成本运行，一台笔记本 + Docker Desktop 即可全量演示

### 9.2 零成本依赖清单

```
✅ Ollama (本地)        — 免费开源，支持 qwen2/Llama3 量化
✅ PostgreSQL (Docker)  — 免费社区版
✅ Qdrant (Docker)      — 免费单节点
✅ Redis (Docker)       — 免费
✅ MinIO (Docker)       — 免费，S3 兼容
✅ Spring Boot          — 免费
✅ FastAPI              — 免费
✅ React + Vite         — 免费
✅ Ant Design Pro       — 免费开源
✅ Docker Compose       — 免费
```

---

## 10. 面试亮点指南

### 10.1 你的项目可以讲什么（按深度排序）

| 层次 | 话题 | 匹配岗位方向 |
|------|------|-------------|
| 🌟 | 混合检索: 向量 + BM25 + RRF | 算法/后端 |
| 🌟 | 流式架构: SSE vs WebSocket | 后端/全栈 |
| 🌟 | 多租户隔离: Row-Level Security vs Schema-per-Tenant | 后端/架构 |
| 🌟 | 异步管道: 消息队列解耦上传与检索 | 后端/架构 |
| 🌟 | 微服务拆分: Java 控制面 / Python AI 面 | 架构/全栈 |
| 🌟 | 成本优化: 合并不牺牲接口抽象 | 架构/后端 |
| 💪 | LangGraph Agent 状态机 + Function Calling | AI Agent |
| 💪 | Rerank 效果提升: 为什么检索后还要精排 | 算法 |
| 💪 | RAGAS 评测体系: 如何量化回答质量 | 算法/MLOps |
| 👍 | MCP 协议集成: 让 Agent 调用外部工具 | AI/后端 |
| 👍 | Docker Compose 一键部署 CI/CD | DevOps |
| 👍 | 前端流式渲染 + 引用高亮用户体验 | 前端 |

### 10.2 常见面试问题与回答思路

Q: 你这个项目用了多少服务？是不是过度设计？
A: 看起来服务多，但每个都有明确职责。我们做了合并不减能力的优化：Embed-Rerank 合入 Retrieval 是一个接口扩展，Catalog 合入 BFF 因为配置下发不是高频。合并后 10 个服务在 16GB 机器上跑得很稳。

Q: 为什么不用 LangChain 全家桶？
A: LangChain 抽象层太重，调试困难。我们底层还是用 LangGraph 做 Agent，但检索管道是自己实现的，这样面试能讲清楚每一步在干什么。

Q: 企业内部系统需要微服务吗？
A: 单体也能做。选择微服务是为了：1) Java/Python 各取所长 2) 每个服务可以独立测试和扩展 3) 展示微服务设计能力本身就是这个项目的加分项

### 10.3 必须准备的 Demo 场景

| 场景 | 演示内容 | 预期效果 |
|------|----------|----------|
| 上传年报 PDF | 拖拽上传 → 进度提示 → 状态变为已索引 | < 30s |
| 提问 | 去年公司营收是多少？利润增长趋势如何？ | 带引用片段的流式回答 |
| 追问 | 对比前年的数据呢？ | 理解上下文，正确回答 |
| 检索效果 | 故意问模糊问题，展示 Rerank 后的质量提升 | A/B 对比 |
| 权限控制 | 用不同账号登录，看到不同知识库 | 数据隔离生效 |
| 管理后台 | 文档列表、使用统计、评测看板 | 完整的运营功能 |

---

## 附录 A: 保留原架构的决策记录

| 原始组件 | 处理方式 | 决策理由 |
|----------|----------|----------|
| Edge-Gateway | 保留独立 | 面试展示网关层概念 |
| Auth-RBAC | 保留独立模块 | 权限模型是架构亮点 |
| Chat-BFF | 保留独立 | BFF 承载 SSE 流式代理和会话管理，独立部署便于独立扩缩容；Gateway 保持无状态路由 |
| Ingestion-Orch | 保留独立 | 异步状态机逻辑 |
| Knowledge-Catalog | 合入 BFF | 配置下发非常低频 |
| Agent-Runtime | 保留独立 | Agent 是亮点 |
| Retrieval-Svc | 保留独立 | 核心检索链路 |
| Embed-Rerank | 合入 Retrieval-Svc | 一个接口的事 |
| LLM-Router | 保留独立 (可选) | 按流量决定 |
| Ingestion-Worker | 保留独立 | 异步 Worker |
| MCP-Servers | 按需启停，不纳入默认部署 | P2 特性，仅在需要工具调用时启动 |
| Eval-Judge | Celery Beat 定时任务 | 无需常驻 |

---

## 附录 B: 推荐学习路线

```
第 1 周  — 搭 Docker Compose 骨架, PostgreSQL+Redis+Qdrant 启动
第 2 周  — Java Spring Boot BFF + Auth + 知识库 CRUD
第 3 周  — Python FastAPI 检索服务: Embedding + Qdrant 查询
第 4 周  — 前端 React + Ant Design Pro: 对话界面 + 文档上传
第 5 周  — Agent-Runtime: LangGraph + Function Calling
第 6 周  — Ingestion Worker: 异步解析分块向量化
第 7 周  — 集成测试 + 面试 Demo 准备
第 8 周  — 缓冲区 / Rerank / 评测 / 文档完善
```
