package com.rag.ai.config;

import com.alibaba.cloud.ai.memory.redis.RedissonRedisChatMemoryRepository;
import com.rag.ai.memory.ConversationSummaryManager;
import com.rag.ai.memory.ConversationSummaryProperties;
import com.rag.ai.memory.SummarizingChatMemory;
import org.redisson.api.RedissonClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * Redis 聊天记忆配置
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Configuration
@ConditionalOnProperty(name = "spring.ai.chat.memory.store-type", havingValue = "redis", matchIfMissing = true)
public class RedisMemoryConfig {

    @Value("${spring.data.redis.host:localhost}")
    private String host;

    @Value("${spring.data.redis.port:6379}")
    private int port;

    @Value("${spring.data.redis.password:}")
    private String password;

    /**
     * Redis 聊天记忆存储库
     */
    @Bean
    public ChatMemoryRepository redisChatMemoryRepository() {
        var builder = RedissonRedisChatMemoryRepository.builder()
                .host(host)
                .port(port);

        if (password != null && !password.isEmpty()) {
            builder.password(password);
        }

        return builder.build();
    }

    /**
     * 摘要专用线程池
     */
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

    /**
     * 基于 Redis 的 ChatMemory（支持滑动窗口 + 对话摘要）
     * <p>
     * 使用 SummarizingChatMemory 包装 MessageWindowChatMemory，实现：
     * 1. 滑动窗口：只保留最近 N 条消息在内存中
     * 2. 对话摘要：当消息超过窗口时，将旧消息压缩为摘要存储
     */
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
}
