package com.rag.chat.client.dto.query;

import com.rag.dto.Query;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * 聊天历史查询对象
 *
 * @author liupengtao
 * @date 2026-04-14
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ChatHistoryQry extends Query {

    /**
     * 会话ID
     */
    private String sessionId;
}
