package com.at.study.aimentalhealthassistant.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class EmotionDiaryResponseDTO {
    /**
     * 主键ID
     */
    private Long id;
    /**
     * 今日感想
     */
    private String diaryContent;
    /**
     * 记录日期
     */
    private LocalDate diaryDate;
    /**
     * 重要情绪
     */
    private String dominantEmotion;
    /**
     * 情绪触发因素
     */
    private String emotionTriggers;
    /**
     * 情绪评分（1-10）
     */
    private Integer moodScore;
    /**
     * 睡眠质量
     */
    private Integer sleepQuality;
    /**
     * 压力水平
     */
    private Integer stressLevel;
}
