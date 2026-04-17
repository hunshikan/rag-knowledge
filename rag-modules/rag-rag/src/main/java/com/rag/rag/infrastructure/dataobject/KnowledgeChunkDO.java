package com.rag.rag.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.rag.mybatis.entity.BaseDO;
import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import java.time.LocalDateTime;

/**
 * 知识库文档切片持久化实体，对应 knowledge_chunk 表
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("knowledge_chunk")
public class KnowledgeChunkDO extends BaseDO {
    @TableId(type = IdType.AUTO)
    private Long id;

    private String chunkId;       // 向量库中的文档ID
    private String content;       // 文本内容
    private String title;         // 文档标题
    private String source;        // 来源
    private String metadata;      // JSON 元数据


}
