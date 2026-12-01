package com.at.study.aimentalhealthassistant.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class KnowledgeBasePageResponseDTO {
    private Long id;
    private String baseName;
    private String description;
    private Integer articleCount;
}
