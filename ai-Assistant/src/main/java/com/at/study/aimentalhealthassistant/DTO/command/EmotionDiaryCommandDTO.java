package com.at.study.aimentalhealthassistant.DTO.command;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.ai.tool.annotation.ToolParam;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class EmotionDiaryCommandDTO {
    /**
     * 今日感想
     */
    @ToolParam(description = "今日总结")
    private String diaryContent;
    /**
     * 记录日期
     */
    @ToolParam(description = "记录日期")
    private LocalDate diaryDate;
    /**
     * 重要情绪
     */
    @ToolParam(description = "重要情绪")
    private String dominantEmotion;
    /**
     * 情绪触发因素
     */
    @ToolParam(description = "情绪触发因素")
    private String emotionTriggers;
    /**
     * 情绪评分（1-10）
     */
    @ToolParam(description = "情绪评分（1-10）")
    private Integer moodScore;
    /**
     * 睡眠质量
     */
    @ToolParam(description = "睡眠质量(1-5)")
    private Integer sleepQuality;
    /**
     * 压力水平
     */
    @ToolParam(description = "压力水平(1-5)")
    private Integer stressLevel;
}
