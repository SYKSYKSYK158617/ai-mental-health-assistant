package com.at.study.aimentalhealthassistant.DTO.response;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class KnowledgeDetailResponseDTO {
//             "id": "99",
//            "categoryId": 2,
//            "categoryName": "情绪管理",
//            "title": "测试更新文章",
//            "summary": "string",
//            "content": "测试更新文章内容",
//            "coverImage": "string",
//            "tags": "string",
//            "tagArray": [
//            "string"
//            ],
//            "authorId": 1191,
//            "authorName": "jq_c",
//            "readCount": 0,
//            "status": 1,
//            "statusText": "已发布",
//            "isFavorited": false,
//            "publishedAt": "2026-07-05 13:23:57",
//            "createdAt": "2026-07-04 22:05:37",
//            "updatedAt": "2026-07-07 16:39:47"
    // 文章详情响应体
    // 文章 ID
    private String id;
    // 文章分类 ID
    private String categoryId;
    // 文章分类名称
    private String categoryName;
    // 文章标题
    private String title;
    // 文章摘要
    private String summary;
    // 文章内容
    private String content;
    // 文章封面图片
    private String coverImage;
    // 文章标签
    private String tags;
    // 文章标签数组*
    private String[] tagArray;
    // 文章作者 ID
    private Long authorId;
    // 文章作者名称
    private String authorName;
    // 文章阅读量
    private Integer readCount;
    // 文章状态
    private Integer status;
    // 文章状态文本*
    private String statusText;
    // 文章是否收藏*
    private Boolean isFavorited;
    // 文章发布时间时间
    private LocalDateTime publishedAt;
    // 文章创建时间
    private LocalDateTime createdAt;
    // 文章更新时间
    private LocalDateTime updatedAt;
}
