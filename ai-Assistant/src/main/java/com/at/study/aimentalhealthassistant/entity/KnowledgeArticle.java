package com.at.study.aimentalhealthassistant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@TableName("knowledge_article")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeArticle {
    // 文章ID（ASSIGN_UUID：MyBatis-Plus 自动生成32位无连字符UUID，与历史数据格式统一）
    @TableId(value = "id", type = IdType.ASSIGN_UUID)
    private String id;

    // 分类ID
    @TableField("category_id")
    private String categoryId;

    // 标题
    private String title;

    // 摘要
    private String summary;

    // 正文内容
    private String content;

    // 封面图片
    @TableField("cover_image")
    private String coverImage;

    // 标签（逗号分隔）
    private String tags;

    // 作者ID
    @TableField("author_id")
    private Long authorId;

    // 阅读量
    @TableField("read_count")
    private Integer readCount;

    // 状态：0=草稿 1=已发布
    private Integer status;

    // 发布时间
    @TableField("published_at")
    private LocalDateTime publishedAt;

    // 创建时间
    @TableField("created_at")
    private LocalDateTime createdAt;

    // 更新时间
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
