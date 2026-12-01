package com.at.study.aimentalhealthassistant.service;

import com.at.study.aimentalhealthassistant.DTO.response.ConsultationMessageResponseDTO;
import com.at.study.aimentalhealthassistant.entity.ConsultationMessage;
import com.at.study.aimentalhealthassistant.mapper.ConsultationMessageMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ConsultationMessageService {
    @Autowired
    private ConsultationMessageMapper consultationMessageMapper;

    /**
     * 保存用户消息到数据库
     * @param sessionId 会话ID
     * @param content 消息内容
     * @param emotion_tag 情绪标签
     * @return 保存后的ConsultationMessage对象
     */
    public ConsultationMessage saveUserMessage(Long sessionId, String content, String emotion_tag){
        //构建ConsultationMessage对象
        ConsultationMessage userMessage = ConsultationMessage.builder()
                .sessionId(sessionId)
                .senderType(1) // 1表示用户
                .messageType(1) // 1表示文本消息
                .content(content)
                .emotionTag(emotion_tag)
                .aiModel(null) // 用户消息不涉及AI模型
                .createdAt(LocalDateTime.now())
                .build();

        // 保存到数据库
        consultationMessageMapper.insert(userMessage);

        return userMessage;
    }

    public ConsultationMessage saveAimessage(Long sessionId,String content,String aiModel){
        //构建ConsultationMessage对象
        ConsultationMessage aiMessage = ConsultationMessage.builder()
                .sessionId(sessionId)
                .senderType(2) // 2表示AI助手
                .messageType(1) // 1表示文本消息
                .content(content)
                .emotionTag(null) // AI助手消息不涉及情绪标签
                .aiModel(aiModel)
                .createdAt(LocalDateTime.now())
                .build();
        //插入数据库
        consultationMessageMapper.insert(aiMessage);
        return aiMessage;
    }

    /**
     * 根据会话ID获取消息数量
     * @param sessionId
     * @return
     */
    public Integer getMessageCountBySessionId(Long sessionId){
        LambdaQueryWrapper<ConsultationMessage> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ConsultationMessage::getSessionId, sessionId);

        Long count = consultationMessageMapper.selectCount(queryWrapper);
        return count.intValue();
    }

    /**
     * 根据会话ID获取最后一条消息
     * @param sessionId
     * @return
     */
    public ConsultationMessageResponseDTO getLastMessageBySessionId(Long sessionId){
        LambdaQueryWrapper<ConsultationMessage> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ConsultationMessage::getSessionId, sessionId)
                .orderByDesc(ConsultationMessage::getCreatedAt)
                .last("LIMIT 1");

        ConsultationMessage lastMessage = consultationMessageMapper.selectOne(queryWrapper);

        return lastMessage != null ? convertToResponseDTO(lastMessage) : null;


    }

    private ConsultationMessageResponseDTO convertToResponseDTO(ConsultationMessage message) {
        if (message == null) {
            return null;
        }

        // 手动逐字段赋值，确保转换的准确性和可控性
        ConsultationMessageResponseDTO responseDTO = new ConsultationMessageResponseDTO();
        responseDTO.setId(message.getId());
        responseDTO.setSessionId(message.getSessionId());
        responseDTO.setSenderType(message.getSenderType());
        responseDTO.setMessageType(message.getMessageType());
        responseDTO.setContent(message.getContent());
        responseDTO.setEmotionTag(message.getEmotionTag());
        responseDTO.setAiModel(message.getAiModel());
        responseDTO.setCreatedAt(message.getCreatedAt());

        // 设置描述字段（通过实体方法获取）
        responseDTO.setSenderTypeDesc(message.getSenderTypeDesc());
        responseDTO.setMessageTypeDesc(message.getMessageTypeDesc());

        // 计算消息长度
        responseDTO.calculateContentLength();

        return responseDTO;
    }

    /**
     * 根据会话ID获取消息列表
     * @param sessionId
     * @return
     */
    public List<ConsultationMessage> getSessionList(String sessionId) {
        LambdaQueryWrapper<ConsultationMessage> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ConsultationMessage::getSessionId, sessionId)
                .orderByDesc(ConsultationMessage::getCreatedAt);
        List<ConsultationMessage> messages = consultationMessageMapper.selectList(queryWrapper);
        return messages;
    }
}
