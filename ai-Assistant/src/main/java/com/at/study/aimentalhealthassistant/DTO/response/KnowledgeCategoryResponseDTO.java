package com.at.study.aimentalhealthassistant.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class KnowledgeCategoryResponseDTO {
//    "id": 4,
//            "categoryName": "人际关系",
//            "description": "人际交往和关系处理",
//            "sortOrder": 10,
//            "status": 1,
//            "statusText": "启用",
//            "articleCount": 287,
//            "createdAt": "2025-09-04 12:50:03",
//            "updatedAt": "2025-09-13 11:48:16"

    public String id;
    public String categoryName;
    public String description;
    public Integer sortOrder;
    public Integer status;
    public String statusText;
    public Integer articleCount;
    public String createdAt;
    public String updatedAt;

}
