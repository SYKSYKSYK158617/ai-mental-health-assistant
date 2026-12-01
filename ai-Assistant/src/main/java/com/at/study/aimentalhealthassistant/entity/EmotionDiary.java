package com.at.study.aimentalhealthassistant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class EmotionDiary {

    // 主键ID
    @TableId(type = IdType.AUTO)
    private Long id;

    // 用户ID
    @TableField("user_id")
    private Long userId;

    /**
     * 今日感想
     */
    @TableField("diary_content")
    private String diaryContent;
    /**
     * 记录日期
     */
    @TableField("diary_date")
    private LocalDate diaryDate;
    /**
     * 重要情绪
     */
    @TableField("dominant_emotion")
    private String dominantEmotion;
    /**
     * 情绪触发因素
     */
    @TableField("emotion_triggers")
    private String emotionTriggers;
    /**
     * 情绪评分（1-10）
     */
    @TableField("mood_score")
    private Integer moodScore;
    /**
     * 睡眠质量
     */
    @TableField("sleep_quality")
    private Integer sleepQuality;
    /**
     * 压力水平
     */
    @TableField("stress_level")
    private Integer stressLevel;

    // AI分析结果
    @TableField("ai_emotion_analysis")
    private String aiEmotionAnalysis;

    // AI分析更新时间
    @TableField("ai_analysis_updated_at")
    private LocalDateTime aiAnalysisUpdatedAt;

    // 创建时间
    @TableField("created_at")
    private LocalDateTime createdAt;

    // 更新时间
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
