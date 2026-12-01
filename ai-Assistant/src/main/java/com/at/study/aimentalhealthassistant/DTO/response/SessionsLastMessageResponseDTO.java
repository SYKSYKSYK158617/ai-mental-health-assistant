package com.at.study.aimentalhealthassistant.DTO.response;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SessionsLastMessageResponseDTO {
//             "id": 31925,
//            "userId": 71,
//            "userNickname": "string",
//            "sessionTitle": "宁渡AI助手 - 2026/7/11 18:09:33",
//            "startedAt": "2026-07-11 18:09:34",
//            "durationMinutes": 1366,
//            "messageCount": 2,
//            "lastMessageContent": "我理解你可能需要一些温暖和鼓励。作为文字AI，我虽然无法发送真实的表情图片，但可以用文字给你一个温暖的微笑 :) \n\n如果你现在感到孤单或需要倾诉，我随时在这里倾听。记住，你的感受很重要，也值得被认真...",
//            "lastMessageTime": "2026-07-11 18:09:49"

    // 会话ID
    private Long id;
    // 用户ID
    private Long userId;
    // 用户昵称
    private String userNickname;
    // 会话标题
    private String sessionTitle;
    // 会话开始时间
    private LocalDateTime startedAt;
    // 会话持续时间（分钟）
    private Integer durationMinutes;
    // 会话消息数量
    private Integer messageCount;
    // 最后一条消息内容
    private String lastMessageContent;
    // 最后一条消息时间
    private LocalDateTime lastMessageTime;
}
