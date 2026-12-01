package com.at.study.aimentalhealthassistant.tools;

import com.at.study.aimentalhealthassistant.DTO.command.SessionEmotionAnalysisCommandDTO;

import com.at.study.aimentalhealthassistant.entity.ConsultationSession;
import com.at.study.aimentalhealthassistant.mapper.ConsultationSessionMapper;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;

@Slf4j
@Component
public class AnalyzeEmotionTool {
    @Autowired
    private ConsultationSessionMapper consultationSessionMapper;

    /*
    {"isNegative": false, "emotionScore": 50, "riskLevel": 0, "riskDescription": "当前情绪状态稳定，无需特别关注", "suggestion": "情绪状态平稳，慢慢来就好", "improvementSuggestions": ["保持规律作息", "适当运动", "与朋友交流"], "primaryEmotion": "中性"}
     */
    @Tool(description = "创建/修改情绪花园分析。")
    public String analyzeEmotionGarden(SessionEmotionAnalysisCommandDTO request, ToolContext toolContext) {
        log.info("========== 调用MCP工具：analyzeEmotionGarden() ==========");
        log.info(String.format("| 参数 request 为： %s", request));
        // 这里可以调用服务层的方法来处理请求，例如进行情绪分析
        String finalAnalysis = String.format(
                "{\"isNegative\": %b, \"emotionScore\": %d, \"riskLevel\": %d, \"riskDescription\": \"%s\", \"suggestion\": \"%s\", \"improvementSuggestions\": [\"%s\", \"%s\", \"%s\"], \"primaryEmotion\": \"%s\"}",
                request.getIsNegative(),
                request.getEmotionScore(),
                request.getRiskLevel(),
                request.getRiskDescription() != null ? request.getRiskDescription() : "",
                request.getSuggestion() != null ? request.getSuggestion() : "",
                request.getImprovementSuggestions() != null && request.getImprovementSuggestions().length > 0 ? request.getImprovementSuggestions()[0] : "",
                request.getImprovementSuggestions() != null && request.getImprovementSuggestions().length > 1 ? request.getImprovementSuggestions()[1] : "",
                request.getImprovementSuggestions() != null && request.getImprovementSuggestions().length > 2 ? request.getImprovementSuggestions()[2] : "",
                request.getPrimaryEmotion() != null ? request.getPrimaryEmotion() : ""
        );

        // 从 ToolContext 中安全地提取会话ID
        Map<String, Object> contextMap = toolContext.getContext();
        Long sessionId = (Long) contextMap.get("sessionId");
        log.info("从 ToolContext 中提取的会话ID: {}", sessionId);

        if(sessionId != null) {
            // 将情绪分析结果存储到数据库中
            //通过sessionId查询会话
            ConsultationSession consultationSession = consultationSessionMapper.selectById(sessionId);
            consultationSessionMapper.update(consultationSession, new LambdaUpdateWrapper<ConsultationSession>()
                    .set(ConsultationSession::getLastEmotionAnalysis, finalAnalysis)
                    .set(ConsultationSession::getLastEmotionUpdatedAt, LocalDateTime.now())
                    .eq(ConsultationSession::getId, sessionId));
        } else {
            log.warn("会话ID为空，无法将情绪分析结果存储到会话上下文中");
            return "创建失败";
        }


        log.info("========== End ==========");
        return "情绪花园分析完成";
    }
}
