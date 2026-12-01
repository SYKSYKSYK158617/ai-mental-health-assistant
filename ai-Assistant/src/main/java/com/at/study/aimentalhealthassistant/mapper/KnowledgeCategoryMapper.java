package com.at.study.aimentalhealthassistant.mapper;

import com.at.study.aimentalhealthassistant.entity.KnowledgeCategory;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface KnowledgeCategoryMapper extends BaseMapper<KnowledgeCategory> {
    @Select("select * from knowledge_category")
    List<KnowledgeCategory> selectAll();
}
