package com.at.study.aimentalhealthassistant.DTO.command;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class KnowledgeBaseCommandDTO {

    private String baseName;

    private String description;

}
