package com.rag.ai.config;

import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.redis.RedisVectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import redis.clients.jedis.JedisPooled;

import java.net.URI;
import java.util.concurrent.TimeUnit;

/**
 * Spring AI 配置类
 *
 * DashScope ChatModel / EmbeddingModel 由 DashScope Starter 根据 spring.ai.dashscope.* 自动创建
 * Spring Data Redis 使用 Lettuce（默认），Redis VectorStore 单独使用 Jedis（JedisPooled）
 * 手动创建 JedisPooled 和 RedisVectorStore，绕过 RedisVectorStoreAutoConfiguration 对 JedisConnectionFactory 的依赖
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Slf4j
@Configuration
public class SpringAiAutoConfig {

    @Bean
    public OkHttpClient okHttpClient() {
        return new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build();
    }

    /**
     * 配置ChatClient - 聊天客户端
     *
     * 基础ChatClient配置,不使用自动RAG(在Service层手动实现RAG)
     * ChatModel 由 DashScope Starter 自动注入
     */
    @Bean
    public ChatClient chatClient(ChatModel chatModel) {
        return ChatClient.builder(chatModel).build();
    }

    @Bean
    public JedisPooled jedisPooled(@Value("${spring.ai.vectorstore.redis.uri}") String redisUri) {
        return new JedisPooled(URI.create(redisUri));
    }

    @Bean
    public RedisVectorStore redisVectorStore(JedisPooled jedisPooled, EmbeddingModel embeddingModel,
            @Value("${spring.ai.vectorstore.redis.index:default-index}") String index,
            @Value("${spring.ai.vectorstore.redis.prefix:default:}") String prefix,
            @Value("${spring.ai.vectorstore.redis.initialize-schema:true}") boolean initializeSchema) {
        // 在创建 RedisVectorStore 之前校验索引维度，不匹配则自动删除旧索引
        VectorIndexValidator.validateAndReconcile(jedisPooled, embeddingModel, index);

        return RedisVectorStore.builder(jedisPooled, embeddingModel)
                .indexName(index)
                .prefix(prefix)
                .initializeSchema(initializeSchema)
                .build();
    }

}
