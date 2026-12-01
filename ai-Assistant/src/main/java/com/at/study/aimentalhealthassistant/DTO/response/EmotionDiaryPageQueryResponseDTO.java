package com.at.study.aimentalhealthassistant.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class EmotionDiaryPageQueryResponseDTO {
//    "id": 1701,
//            "userId": 13961,
//            "username": "root05",
//            "nickname": "root05",
//            "diaryDate": "2026-09-02",
//            "moodScore": 7,
//            "dominantEmotion": "开心",
//            "emotionTriggers": "3453534",
//            "diaryContent": "3423534",
//            "diaryContentPreview": "3423534",
//            "sleepQuality": 4,
//            "stressLevel": 4,
//            "createdAt": "2026-09-02 23:38:14",
//            "updatedAt": "2026-09-02 23:40:57",
//            "aiEmotionAnalysis": "{\"primaryEmotion\":\"开心\",\"emotionScore\":90,\"isNegative\":false,\"riskLevel\":0,\"keywords\":[\"开心\",\"愉悦\",\"放松\"],\"suggestion\":\"继续保持这份好心情\",\"icon\":\"😊\",\"label\":\"开心\",\"riskDescription\":\"情绪稳定\",\"improvementSuggestions\":[\"继续做让你开心的事\",\"记录快乐时光\",\"与朋友分享喜悦\"],\"timestamp\":1716547200000}",
//            "aiAnalysisUpdatedAt": "2026-09-02 23:40:58",
//            "hasAiEmotionAnalysis": true,
//            "aiAnalysisStatus": "COMPLETED",
//            "contentLength": 7
    private Long id;
    private Long userId;
    private String username;     // 用户名
    private String nickname;    // 昵称
    private LocalDate diaryDate;
    private Integer moodScore;
    private String dominantEmotion;
    private String emotionTriggers;
    private String diaryContent;
    private String diaryContentPreview;    // 日记内容预览
    private Integer sleepQuality;
    private Integer stressLevel;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String aiEmotionAnalysis;
    private LocalDateTime aiAnalysisUpdatedAt;
    private Boolean hasAiEmotionAnalysis;   // 是否有AI情绪分析结果
    private String aiAnalysisStatus;    // AI分析状态
    private Integer contentLength;  // 日记内容长度

}
//}
