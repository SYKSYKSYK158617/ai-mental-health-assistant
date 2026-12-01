package com.at.study.aimentalhealthassistant.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@TableName("knowledge_category")
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KnowledgeCategory {
    // 分类ID
    @TableId
    private String id;
    // 分类名称
    @TableField("category_name")
    private String categoryName;
    // 分类描述
    @TableField("description")
    private String description;
    // 排序顺序
    @TableField("sort_order")
    private Integer sortOrder;
    // 状态（0：禁用，1：启用）
    public Integer status;
    // 创建时间
    @TableField("created_at")
    private LocalDateTime createdAt;
    // 更新时间
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
