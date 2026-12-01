package com.at.study.aimentalhealthassistant.tools;

import com.at.study.aimentalhealthassistant.DTO.command.EmotionDiaryCommandDTO;
import com.at.study.aimentalhealthassistant.entity.EmotionDiary;
import com.at.study.aimentalhealthassistant.mapper.EmotionDiaryMapper;
import com.at.study.aimentalhealthassistant.service.EmotionDiaryService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;


@Component
@Slf4j
public class EmotionDiaryTool {

    @Resource
    private EmotionDiaryMapper emotionDiaryMapper;

    @Autowired
    private EmotionDiaryService emotionDiaryService;

    @Tool(description = "创建/新增情绪日记记录。")
    public String createEmotionDiary(EmotionDiaryCommandDTO request, ToolContext toolContext) {
        log.info("========== 调用MCP工具：createEmotionDiary() ==========");
        log.info(String.format("| 参数 request 为： %s", request));
        // 这里可以调用服务层的方法来处理请求，例如保存到数据库
        //获取当前登录用户的id

        EmotionDiary emotionDiary = new EmotionDiary();
        BeanUtils.copyProperties(request, emotionDiary);
        // 从 ToolContext 中安全地提取用户ID
        Map<String, Object> contextMap = toolContext.getContext();
        Long userId = (Long) contextMap.get("userId");

        log.info("从 ToolContext 中提取的用户ID: {}", userId);

        emotionDiary.setUserId(userId);

        emotionDiary.setUpdatedAt(LocalDateTime.now());
        emotionDiary.setCreatedAt(LocalDateTime.now());

        emotionDiaryService.saveEmotionDiary(
                userId,
                request
        );
        log.info("========== End ==========");
        return "情绪日记记录创建成功，用户ID: " + userId;
    }



}
