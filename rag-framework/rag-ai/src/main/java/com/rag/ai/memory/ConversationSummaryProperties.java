package com.rag.ai.memory;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 对话摘要配置属性
 *
 * @author liupengtao
 * @date 2026/4/17
 */
@Data
@Component
@ConfigurationProperties(prefix = "rag.conversation-summary")
public class ConversationSummaryProperties {

    /** 是否启用对话摘要 */
    private boolean enabled = true;

    /** 摘要最大 token 数 */
    private int maxSummaryTokens = 500;

    /** 对话窗口大小（保留的最近消息数） */
    private int windowSize = 10;

    /** 摘要触发阈值（当消息数超过窗口大小+阈值时触发摘要） */
    private int summaryThreshold = 4;

    /** 每次摘要压缩的消息数 */
    private int summaryBatchSize = 4;
}
