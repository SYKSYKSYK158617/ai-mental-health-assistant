package com.at.study.aimentalhealthassistant.mapper;

import com.at.study.aimentalhealthassistant.entity.KnowledgeBase;
import com.at.study.aimentalhealthassistant.entity.KnowledgeBaseArticle;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface KnowledgeBaseArticleMapper extends BaseMapper<KnowledgeBaseArticle> {

    @Select("SELECT article_id FROM user_knowledge_base_article WHERE base_id = #{baseId}")
    List<String> selectArticleId(String baseId);
}
