package com.at.study.aimentalhealthassistant.DTO.command;

import lombok.*;
import org.springframework.ai.tool.annotation.ToolParam;

@Data
@ToString
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class SessionEmotionAnalysisCommandDTO {
    //{"icon": "🤔", "label": "求知", "keywords": ["建议", "求知", "准备", "规划", "咨询"],
    // "riskLevel": 0, "timestamp": 1719216000000, "isNegative": false, "suggestion": "很高兴能为你提供读研建议",
    // "emotionScore": 45, "primaryEmotion": "思考", "riskDescription": "情绪稳定",
    // "improvementSuggestions": ["列出具体问题清单", "咨询学长学姐经验", "规划研究方向", "制定学习计划"]}

    @ToolParam(description = "情绪是否负面：true=负面(悲伤/焦虑/愤怒/恐惧)，false=非负面(开心/平静/期待)")
    private Boolean isNegative;

    @ToolParam(description = "情绪强度0-100：20以下很弱，20-40较弱，40-60中等，60-80较强，80以上强烈")
    private Integer emotionScore;

    @ToolParam(description = "风险等级：0=正常，1=需关注(轻微负面)，2=预警(明显负面)，3=危机(极度负面/自伤)")
    private Integer riskLevel;

    @ToolParam(description = "风险说明：仅当riskLevel≥2时填写，简明描述风险原因，如'持续表达自我否定'")
    private String riskDescription;

    @ToolParam(description = "简短建议1-2句，如'面试失败不代表你不行，继续加油'")
    private String suggestion;

    @ToolParam(description = "3个具体可操作的行动建议，如['总结失败原因','找朋友聊聊','制定改进计划']")
    private String[] improvementSuggestions;

    @ToolParam(description = "当前主导情绪：从[开心,悲伤,焦虑,愤怒,平静,困惑,期待,疲惫]中选择")
    private String primaryEmotion;
}
