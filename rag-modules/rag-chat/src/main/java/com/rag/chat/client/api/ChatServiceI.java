package com.rag.chat.client.api;

import com.rag.chat.client.dto.clientobject.ChatHistoryCO;
import com.rag.chat.client.dto.command.ChatCmd;
import reactor.core.publisher.Flux;

/**
 * 对话服务接口
 *
 * @author liupengtao
 * @date 2026/4/14
 */
public interface ChatServiceI {

    /**
     * 流式对话
     *
     * @param cmd  对话命令
     * @return SSE 格式的流式响应
     */
    Flux<String> streamChat(ChatCmd cmd);

    /**
     * 获取聊天历史
     *
     * @param sessionId 会话ID
     * @return 聊天历史响应
     */
    ChatHistoryCO getHistory(String sessionId);

    /**
     * 清除会话
     *
     * @param sessionId 会话ID
     */
    void clearSession(String sessionId);
}
