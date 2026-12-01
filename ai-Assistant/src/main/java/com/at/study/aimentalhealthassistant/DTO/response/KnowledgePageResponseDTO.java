package com.at.study.aimentalhealthassistant.DTO.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class KnowledgePageResponseDTO {
//    "id": "9a88ee5284331084b9ac407161ebaa20",
//            "categoryId": 4,
//            "categoryName": "人际关系",
//            "title": "测试标题03",
//            "summary": "测试标题03摘要",
//            "authorName": "kk",
//            "readCount": 0,
//            "status": 1,
//            "statusText": "已发布",
//            "isFavorited": false,
//            "favoriteCount": 0,
//            "publishedAt": "2026-09-02 18:36:38",
//            "createdAt": "2026-09-02 18:36:38",
//            "updatedAt": "2026-09-02 18:36:38"
    public String id;
    public String categoryId;
    public String categoryName;
    public String title;
    public String summary;
    public String tags;
    public String authorName;
    public Integer readCount;
    public Integer status;
    public String statusText;
    public Boolean isFavorited;
    public Integer favoriteCount;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    public LocalDateTime publishedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    public LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    public LocalDateTime updatedAt;
}
