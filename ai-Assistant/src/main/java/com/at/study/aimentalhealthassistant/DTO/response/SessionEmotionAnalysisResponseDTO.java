package com.at.study.aimentalhealthassistant.DTO.response;

import lombok.*;
import org.springframework.ai.tool.annotation.ToolParam;

@Data
@ToString
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class SessionEmotionAnalysisResponseDTO {
//    isNegative	Boolean	状态文案"需要关注/很不错"
//    emotionScore	Number (0-100)	强度圆点，≥61 高 / ≥31 中 / 否则低
//    riskLevel	Number	0正常 / 1关注 / 2预警 / 3危机
//    riskDescription	String	风险提示文案（isNegative && riskLevel>1 时显示）
//    suggestion	String	温馨建议（v-if 保护）
//    improvementSuggestions	String[]	疗愈行动列表（v-if 保护）
//    primaryEmotion	String	主导情绪（默认值里有，当前模板未直接渲染）

    //{"icon": "🤔", "label": "求知", "keywords": ["建议", "求知", "准备", "规划", "咨询"],
    // "riskLevel": 0, "timestamp": 1719216000000, "isNegative": false, "suggestion": "很高兴能为你提供读研建议",
    // "emotionScore": 45, "primaryEmotion": "思考", "riskDescription": "情绪稳定",
    // "improvementSuggestions": ["列出具体问题清单", "咨询学长学姐经验", "规划研究方向", "制定学习计划"]}

    // 是否为负面情绪
    @ToolParam(description = "是否为负面情绪")
    private Boolean isNegative;
    // 情绪强度评分，范围为0-100
    @ToolParam(description = "情绪强度评分，范围为0-100")
    private Integer emotionScore;
    // 风险等级，0表示正常，1表示关注，2表示预警，3表示危机
    @ToolParam(description = "风险等级，0表示正常，1表示关注，2表示预警，3表示危机")
    private Integer riskLevel;
    // 风险描述，当isNegative为true且riskLevel大于1时显示
    @ToolParam(description = "风险描述，当isNegative为true且riskLevel大于1时显示")
    private String riskDescription;
    // 温馨建议
    @ToolParam(description = "温馨建议")
    private String suggestion;
    // 疗愈行动列表
    @ToolParam(description = "疗愈行动列表")
    private String[] improvementSuggestions;
    // 主导情绪
    @ToolParam(description = "主导情绪")
    private String primaryEmotion;

}
