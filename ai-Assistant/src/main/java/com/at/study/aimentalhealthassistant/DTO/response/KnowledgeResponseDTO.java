package com.at.study.aimentalhealthassistant.DTO.response;

import lombok.Data;

@Data
public class KnowledgeResponseDTO {
//    {
//        "id": "99",
//            "categoryId": 2,
//            "categoryName": "情绪管理",
//            "title": "测试更新文章",
//            "summary": "string",
//            "coverImage": "string",
//            "tags": "string",
//            "authorId": "1",
//            "readCount": 0,
//            "status": 1,
//            "statusText": "已发布",
//            "isFavorited": false,
//            "publishedAt": "2026-07-05 13:23:57",
//            "createdAt": "2026-07-04 22:05:37",
//            "updatedAt": "2026-07-07 16:39:47"
//    }
    // 文章id
    private String id;
    // 分类id
    private String categoryId;
    // 分类名称
    private String categoryName;
    // 标题
    private String title;
    // 摘要
    private String summary;
    // 封面图片
    private String coverImage;
    // 标签
    private String tags;
    // 作者ID
    private Long authorId;
    // 阅读量
    private Integer readCount;
    // 状态
    private Integer status;
    // 状态文本
    private String statusText;
    // 是否收藏
    private Boolean isFavorited;
    // 发布时间
    private String publishedAt;
    // 创建时间
    private String createdAt;
    // 更新时间
    private String updatedAt;
}
