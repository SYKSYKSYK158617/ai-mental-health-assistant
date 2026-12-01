package com.at.study.aimentalhealthassistant.mapper;

import com.at.study.aimentalhealthassistant.entity.KnowledgeBase;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface KnowledgeBaseMapper extends BaseMapper<KnowledgeBase> {

    void insertKnowledgeArticles(String baseId, List<String> articleId);
}
