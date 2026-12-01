package com.at.study.aimentalhealthassistant.DTO.command;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class KnowledgeCommandDTO {
    // 文章ID
    @TableId("id")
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

}
