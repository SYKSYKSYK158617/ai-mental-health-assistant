package com.at.study.aimentalhealthassistant.DTO.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class ConsultationSessionListResponseDTO {
    // 消息ID
    private Long id;
    // 会话ID
    private Long sessionId;
    // 发送者类型
    private Integer senderType;
    // 发送者类型描述
    private String senderTypeDesc;
    // 消息类型
    private Integer messageType;
    // 消息类型描述
    private String messageTypeDesc;
    // 消息内容
    private String content;
    // 模型名称
    private String aiModel;
    // 创建时间
    private LocalDateTime createdAt;
    // 消息内容长度
    private Integer contentLength;
    // 消息内容预览
    private String contentPreview;
}
