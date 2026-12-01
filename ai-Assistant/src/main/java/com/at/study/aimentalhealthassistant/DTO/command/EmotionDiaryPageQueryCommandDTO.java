package com.at.study.aimentalhealthassistant.DTO.command;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class EmotionDiaryPageQueryCommandDTO {
    /**
     * 当前页
     */
    private String current;
    /**
     * 主要情绪
     */
    private String dominantEmotion;
    /**
     * 情绪分上限
     */
    private Integer maxMoodScore;
    /**
     * 情绪分下限
     */
    private Integer minMoodScore;
    /**
     * 分页数
     */
    private String size;
    /**
     * 用户id
     */
    private String userId;
}
