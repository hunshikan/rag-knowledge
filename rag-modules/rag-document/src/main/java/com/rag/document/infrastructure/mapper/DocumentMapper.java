package com.rag.document.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.rag.document.infrastructure.dataobject.DocumentRecordDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 文档 MyBatis Plus Mapper 接口
 *
 * @author liupengtao
 * @date 2026/4/14
 */
@Mapper
public interface DocumentMapper extends BaseMapper<DocumentRecordDO> {
}
