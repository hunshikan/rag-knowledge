package com.rag.rag.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.rag.rag.infrastructure.dataobject.KnowledgeChunkDO;
import com.rag.rag.infrastructure.dataobject.KnowledgeChunkWithScore;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import java.util.List;

/**
 * 知识库切片 Mapper，提供 MySQL FULLTEXT 关键词检索及文档维护操作
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Mapper
public interface KnowledgeChunkMapper extends BaseMapper<KnowledgeChunkDO> {

    /**
     * 基于 MySQL FULLTEXT 进行关键词检索
     * 返回结果包含 relevance_score（MySQL FULLTEXT 相关性分数）
     */
    @Select("SELECT chunk_id, content, title, source, metadata, " +
            "MATCH(content) AGAINST(#{query} IN NATURAL LANGUAGE MODE) AS relevance_score " +
            "FROM knowledge_chunk " +
            "WHERE MATCH(content) AGAINST(#{query} IN NATURAL LANGUAGE MODE) " +
            "ORDER BY relevance_score DESC " +
            "LIMIT #{limit}")
    List<KnowledgeChunkWithScore> fulltextSearch(@Param("query") String query, @Param("limit") int limit);

    /**
     * 根据文档ID查询所有切片（通过 metadata JSON 中的 documentId）
     */
    @Select("SELECT * FROM knowledge_chunk WHERE JSON_UNQUOTE(JSON_EXTRACT(metadata, '$.documentId')) = #{documentId}")
    List<KnowledgeChunkDO> findByDocumentId(@Param("documentId") String documentId);

    /**
     * 根据文档ID删除所有切片
     */
    @Delete("DELETE FROM knowledge_chunk WHERE JSON_UNQUOTE(JSON_EXTRACT(metadata, '$.documentId')) = #{documentId}")
    int deleteByDocumentId(@Param("documentId") String documentId);
}
