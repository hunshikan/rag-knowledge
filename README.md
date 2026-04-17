# RAG 知识库检索系统

## 1. 项目概述

**项目名称**：rag-knowledge  
**项目定位**：企业级 RAG（Retrieval-Augmented Generation）知识库检索问答系统  
**版本**：1.0.0-SNAPSHOT

### 核心技术栈

| 技术 | 版本 | 说明 |
|------|------|------|
| JDK | 17 | 运行环境 |
| Spring Boot | 3.5.9 | 应用框架 |
| Spring AI | 1.1.0 | AI 能力框架 |
| Spring AI Alibaba | 1.1.0.0-RC2 | DashScope 模型接入 |
| MyBatis-Plus | 3.5.16 | ORM 框架 |
| MySQL | 8.4.0 | 关系型数据库 |
| Redisson | 3.27.2 | Redis 客户端（缓存/分布式锁） |
| Jedis | 5.2.0 | Redis 客户端（向量存储专用） |
| Hutool | 5.8.43 | 工具库 |
| Lock4j | 2.2.7 | 分布式锁 |

---

## 2. 模块架构

### 模块依赖关系图

```
rag-knowledge (根项目)
├── rag-framework (框架层)
│   ├── rag-bom
│   ├── rag-core
│   ├── rag-web
│   ├── rag-mybatis
│   ├── rag-redis
│   └── rag-ai
│
├── rag-modules (业务层)
│   ├── rag-rag
│   ├── rag-chat
│   └── rag-document
│
└── rag-start (启动模块)
```

### 模块职责说明

| 模块 | 类型 | 职责 |
|------|------|------|
| rag-start | 启动模块 | Spring Boot 应用入口，聚合所有业务模块，提供配置文件和 SQL 脚本 |
| rag-core | 框架模块 | 通用基础能力：统一响应体 `Result`、异常体系、Jackson 配置、工具类 |
| rag-ai | 框架模块 | AI 能力封装：DashScope 模型接入、向量存储适配器、文本切片器、Redis 向量库 + 对话记忆 |
| rag-mybatis | 框架模块 | 数据库能力：MyBatis-Plus 集成、MySQL 驱动 |
| rag-redis | 框架模块 | Redis 能力：Redisson 集成、分布式锁（Lock4j）、Caffeine 本地缓存、Fory 序列化 |
| rag-web | 框架模块 | Web 能力：Undertow 容器、参数校验、SpringDoc OpenAPI UI |
| rag-bom | 框架模块 | 依赖版本清单（BOM），统一管理所有内部模块版本 |
| rag-chat | 业务模块 | 智能对话：流式 SSE 对话、会话历史查询、会话清理，依赖 rag-rag 提供 RAG 检索能力 |
| rag-document | 业务模块 | 文档管理：文档导入/更新/删除，自动切片与向量化，双写 Redis 向量库 + MySQL |
| rag-rag | 业务模块 | RAG 引擎核心：混合检索、RRF 融合、Cross-Encoder 重排序、上下文压缩、Query 改写、对话摘要 |

---

## 3. DDD分层架构

各业务模块以包目录实现分层。

### rag-chat / rag-document 五层结构

```
com.rag.{module}/
├── adapter/          # 适配层 - 接收外部请求
│   └── web/          # REST Controller
├── app/              # 应用层 - 编排用例
│   ├── executor/     # 命令/查询执行器（CmdExe / QryExe）
│   └── service/      # 应用服务实现（ServiceI 实现类）
├── client/           # 客户端层 - 对外契约
│   ├── api/          # 服务接口定义（ServiceI）
│   └── dto/          # 数据传输对象（Cmd / Qry / CO）
├── domain/           # 领域层 - 核心业务逻辑
│   ├── model/        # 聚合根 / 实体（Aggregate / Entity）
│   ├── gateway/      # 领域网关接口（Gateway）
│   ├── service/      # 领域服务（DomainService）
│   └── event/        # 领域事件（DomainEvent）
└── infrastructure/   # 基础设施层 - 技术实现
    ├── gatewayimpl/  # Gateway 实现类
    ├── mapper/       # MyBatis Mapper
    ├── dataobject/   # 数据库实体（DO）
    └── convertor/    # 对象转换器（Convertor）
```

### rag-rag 三层结构

```
com.rag.rag/
├── client/           # 客户端层
│   └── api/          # RAG 服务接口（RagServiceApi）
├── domain/           # 领域层
│   ├── service/      # RAG 核心服务（RagService）
│   ├── retrieval/    # 检索能力（向量/关键词/融合/重排序/压缩）
│   ├── query/        # 查询改写（QueryRewriter）
│   └── memory/       # 对话摘要管理（ConversationSummaryManager）
└── infrastructure/   # 基础设施层
    ├── config/       # 配置类（RagProperties）
    ├── dataobject/   # 数据对象
    └── mapper/       # MyBatis Mapper
```

### 命名规范

| 概念 | 命名规范 | 所属层 | 说明 |
|------|----------|--------|------|
| Cmd | `XxxCmd` | client/dto | 命令请求对象（写操作） |
| Qry | `XxxQry` | client/dto | 查询请求对象（读操作） |
| CO | `XxxCO` | client/dto | 客户端对象（返回值） |
| ServiceI | `XxxServiceI` | client/api | 应用服务接口 |
| CmdExe | `XxxCmdExe` | app/executor | 命令执行器 |
| QryExe | `XxxQryExe` | app/executor | 查询执行器 |
| Gateway | `XxxGateway` | domain/gateway | 领域网关接口 |
| Convertor | `XxxConvertor` | infrastructure/convertor | DO ↔ Entity 转换器 |

---

## 4. RAG 检索管线

### 完整流程图

```mermaid
graph TB
    A[用户提问] --> B[Query 改写]
    B --> C{检索模式}
    C -->|hybrid| D[向量检索]
    C -->|hybrid| E[关键词检索 BM25]
    C -->|vector| D
    D --> F[RRF 融合]
    E --> F
    F --> G[Cross-Encoder 重排序]
    G --> H[上下文压缩]
    H --> I[注入对话摘要]
    I --> J[构建 System Prompt]
    J --> K[LLM 流式生成]
    K --> L[SSE 响应]
```

### 各环节说明

| 环节 | 核心类 | 包路径 | 说明 |
|------|--------|--------|------|
| Query 改写 | `QueryRewriter` | `com.rag.rag.domain.query` | 当查询长度在 10~200 字符范围内时，调用 LLM 改写优化查询 |
| 向量检索 | `VectorStoreAdapter` | `com.rag.ai.vectorstore` | 通过 `VectorStoreAdapterFactory` 获取适配器，默认使用 Redis 向量库，相似度阈值 0.5 |
| 关键词检索 | `KeywordRetriever` | `com.rag.rag.domain.retrieval` | 基于 MySQL FULLTEXT 索引的 BM25 关键词检索 |
| RRF 融合 | `RetrievalFusion` | `com.rag.rag.domain.retrieval` | Reciprocal Rank Fusion 算法融合双路结果，常数 k=60 |
| Cross-Encoder 重排序 | `CrossEncoderReranker` | `com.rag.rag.domain.retrieval` | 调用 DashScope `gte-rerank` 模型精排，保留 top-5 |
| 上下文压缩 | `ContextCompressor` | `com.rag.rag.domain.retrieval` | 去重 + 截断，限制总 token ≤ 3000，单片 ≤ 800 字符 |
| 对话摘要 | `ConversationSummaryManager` | `com.rag.rag.domain.memory` | 维护会话摘要，注入 System Prompt 保持多轮上下文 |
| 流式生成 | `RagService` | `com.rag.rag.domain.service` | 通过 Spring AI `ChatClient` 流式调用 LLM，结合 `ChatMemory` 管理对话记忆 |

---

## 5. 文档处理管线

### 文档导入流程

```mermaid
graph TB
    A[上传文档内容] --> B[DocumentImportCmdExe]
    B --> C[SmartTextSplitter 智能切片]
    C --> D{切片策略}
    D -->|recursive| E[RecursiveTextSplitStrategy]
    D -->|structure_aware| F[StructureAwareTextSplitStrategy]
    E --> G[向量化存储]
    F --> G
    G --> H[Redis 向量库写入]
    G --> I[MySQL knowledge_chunk 写入]
    H --> J[更新 rag_document 记录]
    I --> J
```

### 文本切片策略

| 策略 | 实现类 | 说明 |
|------|--------|------|
| 递归切片 | `RecursiveTextSplitStrategy` | 按分隔符层级递归拆分，支持重叠，适用于通用文本 |
| 结构感知 | `StructureAwareTextSplitStrategy` | 识别 Markdown 标题/列表等结构，保持语义完整性 |

切片由 `TextSplitterFactory` 根据配置 `rag.splitter.mode` 选择策略，`SmartTextSplitter` 作为统一入口负责调度。

- **切片参数**：目标大小 400 字符，范围 200~600 字符，重叠 50 字符

### 文档生命周期

| 操作 | 执行器 | 行为 |
|------|--------|------|
| 导入 | `DocumentImportCmdExe` | 切片 → 向量化 → 双写（Redis + MySQL） → 创建文档记录 |
| 更新 | `DocumentUpdateCmdExe` | 删除旧切片 → 重新切片 → 向量化 → 双写 → 更新文档记录 |
| 删除 | `DocumentDeleteCmdExe` | 清理 Redis 向量数据 → 删除 MySQL 切片和文档记录 |

---

## 6. API 接口

### 智能对话接口

| 方法 | 路径 | 说明 |
|------|------|------|
| `POST` | `/api/v1/chat/completions` | 发起 RAG 增强的流式对话（SSE `text/event-stream`） |
| `GET` | `/api/v1/chat/history/{sessionId}` | 获取指定会话的完整对话历史 |
| `DELETE` | `/api/v1/chat/session/{sessionId}` | 清除指定会话的历史记录和上下文 |

### 文档管理接口

| 方法 | 路径 | 说明 |
|------|------|------|
| `POST` | `/api/v1/document/import` | 导入文档（Markdown/TXT），自动切片并向量化存储 |
| `PUT` | `/api/v1/document/{documentId}` | 更新文档内容，自动重新切片与向量化 |
| `DELETE` | `/api/v1/document/{documentId}` | 删除文档，同时清理向量库和 MySQL 数据 |

> API 文档（Swagger UI）开发环境访问：`http://localhost:8080/swagger-ui/index.html`

---

## 7. 数据存储

### MySQL 表结构

**数据库**：`rag-test`

#### rag_document — RAG 文档记录表

| 字段 | 类型 | 说明 |
|------|------|------|
| id | BIGINT (PK, 自增) | 主键 |
| document_id | VARCHAR(64) UNIQUE | 文档唯一标识 |
| title | VARCHAR(255) | 文档标题 |
| format | VARCHAR(20) | 文档格式（markdown/txt） |
| chunk_count | INT | 切片数量 |
| content_length | INT | 内容长度 |
| status | VARCHAR(20) | 状态（默认 active） |
| created_at | DATETIME | 创建时间 |
| updated_at | DATETIME | 更新时间 |

#### knowledge_chunk — 知识库文本块表

| 字段 | 类型 | 说明 |
|------|------|------|
| id | BIGINT (PK, 自增) | 主键 |
| chunk_id | VARCHAR(64) UNIQUE | 向量库中的文档 ID |
| content | TEXT | 文本内容（FULLTEXT 索引，ngram 分词） |
| title | VARCHAR(256) | 文档标题 |
| source | VARCHAR(256) | 来源 |
| metadata | JSON | 元数据 |
| created_at | DATETIME | 创建时间 |

> `knowledge_chunk.content` 建有 `FULLTEXT INDEX ft_content ... WITH PARSER ngram`，用于 BM25 关键词检索。

### Redis 用途

| 用途 | 说明 |
|------|------|
| 向量存储 | Redis Stack 的 `RedisVectorStore`，索引名 `rag-knowledge-index`，前缀 `rag:doc:`，向量维度 1024 |
| 对话记忆 | Spring AI Alibaba `memory-redis`，按 `sessionId` 存储多轮对话历史 |
| 分布式锁 | Redisson + Lock4j，超时 3s，过期 30s |
| 通用缓存 | Redisson + Caffeine 多级缓存 |

---

## 8. 配置说明

### 核心配置项一览

所有 RAG 配置前缀为 `rag.*`，由 `RagProperties` 绑定。

| 配置项 | 默认值 | 说明 |
|--------|--------|------|
| `rag.splitter.mode` | `recursive` | 切片模式：recursive / structure_aware |
| `rag.splitter.target-chunk-size` | `400` | 目标切片大小（字符数） |
| `rag.splitter.min-chunk-size` | `200` | 最小切片大小 |
| `rag.splitter.max-chunk-size` | `600` | 最大切片大小 |
| `rag.splitter.overlap-size` | `50` | 切片重叠大小 |
| `rag.splitter.content-type-detection` | `true` | 是否启用内容类型检测 |
| `rag.retrieval.mode` | `hybrid` | 检索模式：vector / hybrid |
| `rag.retrieval.vector-top-k` | `10` | 向量检索召回数量 |
| `rag.retrieval.keyword-top-k` | `10` | 关键词检索召回数量 |
| `rag.retrieval.final-top-k` | `5` | 融合后最终返回数量 |
| `rag.retrieval.rrf-k` | `60` | RRF 融合常数 |
| `rag.context-compression.enabled` | `true` | 是否启用上下文压缩 |
| `rag.context-compression.max-tokens` | `3000` | 压缩后最大 token 数 |
| `rag.context-compression.chunk-max-chars` | `800` | 单个切片最大字符数 |
| `rag.context-compression.dedup-prefix-length` | `100` | 去重比较前缀长度 |
| `rag.query-rewrite.enabled` | `true` | 是否启用查询改写 |
| `rag.query-rewrite.min-length` | `10` | 触发改写最小查询长度 |
| `rag.query-rewrite.max-length` | `200` | 改写后最大查询长度 |
| `rag.rerank.enabled` | `true` | 是否启用 Cross-Encoder 重排序 |
| `rag.rerank.top-k` | `5` | 重排序后保留数量 |
| `rag.rerank.model` | `gte-rerank` | 重排序模型 |
| `rag.conversation-summary.enabled` | `true` | 是否启用对话摘要 |
| `rag.conversation-summary.max-summary-tokens` | `500` | 摘要最大 token 数 |

### AI 模型配置

| 配置项 | 值 | 说明 |
|--------|-----|------|
| `spring.ai.dashscope.chat.options.model` | `qwen-plus` | 对话模型 |
| `spring.ai.dashscope.chat.options.temperature` | `0.3` | 温度参数 |
| `spring.ai.dashscope.embedding.options.model` | `text-embedding-v3` | 向量化模型 |
| `spring.ai.dashscope.embedding.options.dimensions` | `1024` | 向量维度 |
| `spring.ai.chat.memory.store-type` | `redis` | 对话记忆存储类型 |

### 多环境配置策略

| 文件 | 说明 |
|------|------|
| `application.yml` | 公共配置（服务器、日志、Spring AI 模型参数、MyBatis、RAG 参数） |
| `application-dev.yml` | 开发环境（端口 8080、数据源、Redis 地址、API Key、Redisson、Swagger 开放） |
| `application-prod.yml` | 生产环境（独立配置） |

通过 Maven Profile 激活：`-P dev`（默认）/ `-P prod` / `-P local`

---

## 9. 设计模式

| 设计模式 | 应用场景 | 实现类/位置 |
|----------|----------|-------------|
| **CQRS** | 命令与查询职责分离 | `ChatCmdExe` / `ChatHistoryQryExe`（app/executor） |
| **DDD 聚合** | 文档领域建模 | `DocumentAggregate` / `DocumentChunk`（domain/model） |
| **DDD Gateway** | 领域与基础设施解耦 | `DocumentGateway`（domain/gateway）→ `DocumentGatewayImpl`（infrastructure/gatewayimpl） |
| **DDD 领域事件** | 领域事件驱动 | `event/`（domain/event） |
| **DDD 领域服务** | 核心业务逻辑 | `RagService`（domain/service） |
| **策略模式** | 文本切片策略可切换 | `TextSplitStrategy` 接口 → `RecursiveTextSplitStrategy` / `StructureAwareTextSplitStrategy` |
| **工厂模式** | 切片器/向量存储创建 | `TextSplitterFactory` / `VectorStoreAdapterFactory` |
| **适配器模式** | 向量数据库可替换 | `VectorStoreAdapter` 接口 → `RedisVectorStoreAdapter` |
| **Gateway 模式** | 数据访问抽象 | 领域层定义 Gateway 接口，基础设施层提供实现 |

---

## 10. 快速开始

### 环境要求

| 依赖 | 版本要求 | 说明 |
|------|----------|------|
| JDK | 17+ | 必须 |
| Maven | 3.8+ | 构建工具 |
| MySQL | 8.0+ | 关系型数据库 |
| Redis Stack | 7.2+ | 需要 RediSearch + RedisJSON 模块支持向量检索 |
| DashScope API Key | - | 阿里云百炼 API 密钥 |

### 启动步骤

1. **创建数据库**

```sql
CREATE DATABASE `rag-test` DEFAULT CHARACTER SET utf8mb4;
```

执行 `rag-start/src/main/resources/sql/schema.sql` 初始化表结构。

2. **修改配置**

编辑 `rag-start/src/main/resources/application-dev.yml`：
- 修改 MySQL 连接地址、用户名、密码
- 修改 Redis 地址和密码
- 填写 DashScope API Key（`spring.ai.dashscope.api-key`）

3. **构建项目**

```bash
mvn clean package -P dev -DskipTests
```

4. **启动服务**

```bash
java -jar rag-start/target/rag-server.jar
```

5. **验证服务**

- API 文档：`http://localhost:8080/swagger-ui/index.html`
- 健康检查：`http://localhost:8080/actuator/health`
