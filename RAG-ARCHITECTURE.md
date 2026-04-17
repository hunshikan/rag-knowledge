# RAG 知识库问答系统输出件要求

## 一、RAG 核心流程

系统采用 **检索增强生成（Retrieval-Augmented Generation）** 架构，完整流程如下：

```
用户问题 → Query改写 → 混合检索 → RRF融合 → 重排序 → 上下文压缩 → LLM生成回答
```

### 1.1 流程详解

| 步骤 | 组件 | 说明 |
|------|------|------|
| **Query改写** | `QueryRewriter` | 将口语化问题改写为标准查询词，提升召回率。示例："这个规范怎么配" → "该规范的配置步骤与参数说明" |
| **向量检索** | `RedisVectorStoreAdapter` | 使用 DashScope text-embedding-v3 模型生成向量，在 Redis 中进行相似度搜索 |
| **关键词检索** | `KeywordRetriever` | 基于 BM25 算法进行关键词匹配召回 |
| **RRF融合** | `RetrievalFusion` | 使用 Reciprocal Rank Fusion 算法融合双路结果，公式：`score(d) = Σ 1/(k + rank + 1)` |
| **重排序** | `CrossEncoderReranker` | 使用 gte-rerank 模型对融合结果进行精细重排序 |
| **上下文压缩** | `ContextCompressor` | 去重、截断、Token总量控制，确保上下文不超过模型限制 |
| **LLM生成** | `ChatClient` | 基于检索上下文和对话历史，流式生成回答 |

### 1.2 核心代码入口

```java
// RagService.hybridRetrieve()
public List<Document> hybridRetrieve(String query) {
    // 1. Query 改写
    String rewrittenQuery = queryRewriter.rewrite(query);
    
    // 2. 向量检索
    List<Document> vectorResults = adapter.similaritySearch(rewrittenQuery, vectorTopK, threshold);
    
    // 3. 关键词检索
    List<Document> keywordResults = keywordRetriever.search(rewrittenQuery, keywordTopK);
    
    // 4. RRF 融合
    List<Document> fusedResults = retrievalFusion.fuse(vectorResults, keywordResults, finalTopK);
    
    // 5. 重排序
    List<Document> rerankedResults = crossEncoderReranker.rerank(rewrittenQuery, fusedResults);
    
    // 6. 上下文压缩
    return contextCompressor.compress(rerankedResults);
}
```

---

## 二、文档分片策略

系统使用 `SmartTextSplitter` 实现智能文本切片，采用**策略模式（Strategy Pattern）**支持多种切分策略，通过 `TextSplitterFactory` 在运行时根据配置选择具体策略。

### 2.1 切片模式

| 模式 | 实现类 | 适用场景 |
|------|--------|----------|
| `recursive` | `RecursiveTextSplitStrategy` | 通用文档，多层级递归切分 |
| `structure_aware` | `StructureAwareTextSplitStrategy` | 结构化文档，按标题/章节切分 |

### 2.2 递归切分策略（RecursiveTextSplitStrategy）

采用 **3层递归切分**：

```
原始文本 → 段落分割 → 段落合并 → 句子级切分+重叠 → 最终切片
```

#### 第1层：段落分割
- 按 `\n\n` 分割文本为独立段落
- 过滤空段落

#### 第2层：段落合并
- 将短段落合并至目标大小（targetChunkSize: 400字符）
- 单段落超过 maxChunkSize（600字符）则单独处理

#### 第3层：句子级切分+重叠
- 超长块按句子边界切分
- **多优先级边界识别**：换行 > 中文句末标点 > 英文句末标点
- 相邻切片保留重叠（overlapSize: 50字符），保证上下文连贯

### 2.3 增强特性

| 特性 | 说明 |
|------|------|
| **URL断行修复** | 检测并修复被换行符打断的URL链接 |
| **CJK中文词软换行修复** | 移除中文词语中间的换行符 |
| **列表项保护** | 识别列表编号（如 "1. "），避免误切 |
| **内容类型检测** | 自动识别切片类型：procedure/warning/example/definition/general |

### 2.4 配置参数

```yaml
rag:
  splitter:
    mode: recursive           # 切片模式
    target-chunk-size: 400    # 目标切片大小（字符）
    min-chunk-size: 200       # 最小切片大小
    max-chunk-size: 600       # 最大切片大小
    overlap-size: 50          # 重叠大小
    content-type-detection: true  # 内容类型检测
```

---

## 三、Redis 在项目中的作用

Redis 在本项目中承担**三大核心角色**：

### 3.1 向量数据库（Vector Store）

**存储内容**：文档切片的向量嵌入

**关键组件**：`RedisVectorStoreAdapter`

```java
@Component
public class RedisVectorStoreAdapter implements VectorStoreAdapter {
    private static final int EMBEDDING_BATCH_SIZE = 10; // DashScope API限制
    
    @Override
    public void addDocuments(List<Document> documents) {
        // 分批处理，每批最多10个文档
        // 调用 DashScope text-embedding-v3 生成向量
        // 存储到 Redis 向量索引
    }
    
    @Override
    public List<Document> similaritySearch(String query, int topK, double threshold) {
        // 向量相似度搜索
    }
}
```

**注意事项**：
- DashScope Embedding API 限制单次请求最多 10 个文本
- 需要分批处理大量文档

### 3.2 聊天记忆存储（Chat Memory）

**存储内容**：会话消息历史

**关键组件**：`RedisMemoryConfig`，采用装饰器模式，`SummarizingChatMemory` 包装 `MessageWindowChatMemory`

```java
@Bean
public ChatMemory chatMemory(ChatMemoryRepository chatMemoryRepository,
                              ConversationSummaryManager summaryManager,
                              ConversationSummaryProperties properties,
                              RedissonClient redissonClient,
                              @Qualifier("summaryTaskExecutor") TaskExecutor taskExecutor) {
    // 创建基础的 MessageWindowChatMemory，窗口大小从配置读取
    int windowSize = properties.getWindowSize();
    ChatMemory delegate = MessageWindowChatMemory.builder()
            .chatMemoryRepository(chatMemoryRepository)
            .maxMessages(windowSize * 2)  // 设置较大的上限，由 SummarizingChatMemory 控制实际窗口
            .build();

    // 使用 SummarizingChatMemory 包装，添加摘要功能
    return new SummarizingChatMemory(delegate, summaryManager, properties, redissonClient, taskExecutor);
}
```

**设计要点**：
- `MessageWindowChatMemory` 作为底层 delegate，`maxMessages` 设为 `windowSize * 2`
- `SummarizingChatMemory` 装饰 delegate，增加摘要生成和分布式锁功能
- 注入 `RedissonClient`（分布式锁）和 `TaskExecutor`（异步摘要线程池）

**存储结构**：
- Key格式：由 Spring AI Redis ChatMemory 自动管理
- 支持滑动窗口 + 摘要压缩双重机制

### 3.3 对话摘要缓存

**存储内容**：长对话的历史摘要

**关键组件**：`ConversationSummaryManager`

```java
private static final String SUMMARY_KEY_PREFIX = "chat:summary:";

public boolean updateSummary(String sessionId, List<String> oldMessages) {
    String existingSummary = getSummary(sessionId);
    String newSummary = generateSummary(existingSummary, oldMessages); // LLM生成
    RedisUtils.setCacheObject(SUMMARY_KEY_PREFIX + sessionId, newSummary);
    return true;  // 成功返回true，异常时返回false（用于降级判断）
}
```

**存储结构**：
- Key格式：`chat:summary:{sessionId}`
- Value：对话摘要文本

## 3.4 分布式锁

**用途**：并发控制

**使用场景**：

| 场景 | 说明 |
|------|------|
| **防止重复导入文档** | 使用 Lock4j 注解，防止并发导入相同文档 |
| **对话摘要并发控制** | 按会话粒度（conversationId）加锁，锁 Key 格式：`chat:summary:lock:{conversationId}`，保护"读消息→生成摘要→清理旧消息"的完整流程，clear 操作也在同一把锁内执行 |

**配置**：
```yaml
lock4j:
  acquire-timeout: 3000   # 获取锁超时时间
  expire: 30000           # 锁过期时间
```

---

## 四、长对话处理机制

系统采用 **滑动窗口 + 对话摘要** 双重机制处理长对话：

### 4.1 滑动窗口（MessageWindowChatMemory）

```
┌─────────────────────────────────────────┐
│  会话消息队列（最多保留10条）              │
├─────────────────────────────────────────┤
│  [User] 最近的问题                       │
│  [Assistant] 最近的回答                  │
│  ...                                    │
│  [User] 第N-9条消息                      │
│  [Assistant] 第N-10条消息（最旧保留）     │
└─────────────────────────────────────────┘
                    ↓ 超出窗口的消息
            触发摘要压缩
```

### 4.2 对话摘要机制

当消息数超过窗口阈值时，系统自动将滑出窗口的旧消息压缩为摘要：

```java
public boolean updateSummary(String sessionId, List<String> oldMessages) {
    // 1. 获取已有摘要
    String existingSummary = getSummary(sessionId);
    
    // 2. 使用 LLM 生成新摘要（整合旧摘要+新消息）
    String newSummary = generateSummary(existingSummary, oldMessages);
    
    // 3. 存储到 Redis
    RedisUtils.setCacheObject(SUMMARY_KEY_PREFIX + sessionId, newSummary);
    return true;  // 成功返回true，异常时返回false
}
```

### 4.3 异步摘要执行

摘要生成通过专用线程池（`summaryTaskExecutor`）异步执行，不阻塞 `ChatMemory.add()` 调用，确保用户发送消息时无感知延迟：

```java
@Bean("summaryTaskExecutor")
public TaskExecutor summaryTaskExecutor() {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(2);
    executor.setMaxPoolSize(4);
    executor.setQueueCapacity(100);
    executor.setThreadNamePrefix("summary-");
    executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
    executor.initialize();
    return executor;
}
```

### 4.4 并发安全（分布式锁）

使用 Redisson 分布式锁按会话粒度保护摘要流程，避免同一会话的并发请求导致消息丢失或重复摘要：

- 锁 Key 格式：`chat:summary:lock:{conversationId}`
- 保护范围：读消息 → 生成摘要 → 清理旧消息（含 clear 操作）
- 同一会话串行执行，不同会话互不影响

### 4.5 失败降级策略

当 LLM 调用或 Redis 操作失败时，系统自动降级：

- `updateSummary` 返回 `false`，旧消息**保留在窗口中不删除**
- 系统退化为纯滑动窗口模式，保证对话不中断
- 下次触发时重新尝试摘要生成

### 4.6 摘要注入流程

在生成回答时，系统会自动注入对话摘要：

```java
public Flux<String> chatWithContext(String sessionId, String userMessage, List<Document> contexts) {
    // 获取对话摘要
    String summary = conversationSummaryManager.getSummary(sessionId);
    
    // 注入到 system prompt
    String systemPrompt = SYSTEM_PROMPT_TEMPLATE.replace("{context}", contextPrompt);
    if (summary != null && !summary.isEmpty()) {
        systemPrompt += "\n\n[历史对话摘要]\n" + summary;
    }
    
    // 调用 LLM
    return chatClient.prompt()
            .system(systemPrompt)
            .user(userMessage)
            .advisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
            .stream()
            .content();
}
```

### 4.7 摘要生成 Prompt

系统使用 LLM 压缩对话历史：

```
请将以下对话历史压缩为简洁的摘要，保留关键信息和上下文。
摘要控制在 200 字以内，使用第三人称描述。

已有摘要：{existing_summary}
需要压缩的新对话：
{messages}

压缩后的摘要：
```

---

## 五、API 接口说明

### 5.1 文档管理接口

#### POST /api/v1/document/import

**功能**：提交文档内容，自动切片并向量化存储到知识库。

**请求体**：

```json
{
  "content": "# Spring AI 入门指南\n...",
  "title": "Spring AI 入门指南",
  "format": "markdown"
}
```

| 参数 | 类型 | 必填 | 说明 |
|------|------|------|------|
| content | string | 是 | 文档内容（Markdown 或纯文本） |
| title | string | 否 | 文档标题 |
| format | string | 否 | 文档格式：`markdown` / `txt`，默认 `txt` |

**响应**：

```json
{
  "code": "0000",
  "msg": "success",
  "data": {
    "documentId": "550e8400-e29b-41d4-a716-446655440000",
    "chunkCount": 15,
    "status": "SUCCESS"
  }
}
```

---

### 5.2 对话接口

#### POST /api/v1/chat/completions

**功能**：发起对话，支持流式返回（SSE）。

- **Content-Type**：`application/json`
- **Accept**：`text/event-stream`

**请求体**：

```json
{
  "sessionId": "550e8400-e29b-41d4-a716-446655440000",
  "question": "什么是 RAG？"
}
```

| 参数 | 类型 | 必填 | 说明 |
|------|------|------|------|
| sessionId | string | 否 | 会话ID，为空则自动创建新会话 |
| question | string | 是 | 用户问题 |

**响应**：SSE 流式数据

```
data: RAG
data: 是
data: 检索
...
```

---

### 5.3 会话管理接口

#### GET /api/v1/chat/history/{sessionId}

**功能**：查看当前会话的上下文记录。

**响应**：

```json
{
  "code": "0000",
  "msg": "success",
  "data": {
    "sessionId": "550e8400-e29b-41d4-a716-446655440000",
    "messages": [
      { "role": "user", "content": "什么是 RAG？" },
      { "role": "assistant", "content": "RAG 是检索增强生成..." }
    ]
  }
}
```

---

#### DELETE /api/v1/chat/session/{sessionId}

**功能**：重置/清理会话，清除历史记录和上下文。

**响应**：

```json
{
  "code": "0000",
  "msg": "success",
  "data": "会话已清除"
}
```

---

### 5.4 接口汇总

| 方法 | 路径 | 功能 | 是否流式 |
|------|------|------|----------|
| POST | `/api/v1/document/import` | 导入文档 | 否 |
| POST | `/api/v1/chat/completions` | 发起对话 | 是 (SSE) |
| GET | `/api/v1/chat/history/{sessionId}` | 查看会话历史 | 否 |
| DELETE | `/api/v1/chat/session/{sessionId}` | 清理会话 | 否 |

