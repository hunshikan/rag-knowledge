-- 文档记录表
CREATE TABLE IF NOT EXISTS rag_document (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `document_id` varchar(64) NOT NULL,
    `title` varchar(256) DEFAULT NULL,
    `format` varchar(32) DEFAULT NULL,
    `chunk_count` int DEFAULT NULL,
    `content_length` int DEFAULT NULL,
    `status` varchar(32) DEFAULT NULL,
    `create_time` datetime DEFAULT NULL,
    `update_time` datetime DEFAULT NULL,
    `create_user` bigint DEFAULT NULL,
    `update_user` bigint DEFAULT NULL,
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='RAG文档记录表';

-- 知识库文本块表
CREATE TABLE IF NOT EXISTS knowledge_chunk (
    `id` bigint NOT NULL AUTO_INCREMENT,
    `chunk_id` varchar(64) NOT NULL COMMENT '向量库中的文档ID',
    `content` text NOT NULL COMMENT '文本内容',
    `title` varchar(256) DEFAULT '' COMMENT '文档标题',
    `source` varchar(256) DEFAULT '' COMMENT '来源',
    `metadata` json DEFAULT NULL COMMENT '元数据',
    `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
    `update_time` datetime DEFAULT NULL,
    `create_user` bigint DEFAULT NULL,
    `update_user` bigint DEFAULT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_chunk_id` (`chunk_id`),
    FULLTEXT KEY `ft_content` (`content`) /*!50100 WITH PARSER `ngram` */
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识库文本块';
