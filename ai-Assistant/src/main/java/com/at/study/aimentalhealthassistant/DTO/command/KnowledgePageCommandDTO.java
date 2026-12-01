package com.at.study.aimentalhealthassistant.DTO.command;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class KnowledgePageCommandDTO {
    /**
     * 作者
     */
    private String authorName;
    /**
     * 分类
     */
    private String categoryId;
    /**
     * 当前页
     */
    private String currentPage;
    /**
     * 分页数
     */
    private String size;
    /**
     * 状态
     */
    private String status;
    /**
     * 文章标题
     */
    private String title;
}
