package com.at.study.aimentalhealthassistant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("user_knowledge_base_article")
public class KnowledgeBaseArticle {
    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("base_id")
    private Long baseId;
    @TableField("article_id")
    private String articleId;
    @TableField("created_at")
    private LocalDateTime createdAt;
}
