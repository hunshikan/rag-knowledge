-- 测试用 H2 数据库初始化脚本
CREATE TABLE IF NOT EXISTS rag_document (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    document_id VARCHAR(64)  NOT NULL,
    title       VARCHAR(256),
    format      VARCHAR(32),
    chunk_count INT,
    content_length INT,
    status      VARCHAR(32),
    created_at  TIMESTAMP,
    updated_at  TIMESTAMP
);
