package com.at.study.aimentalhealthassistant.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 数据看板统计响应 DTO（GET /api/data-analytics/overview）
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class DataAnalyticsOverviewResponseDTO {

    /**
     * 系统概览（顶部四张卡片）
     */
    private SystemOverview systemOverview;

    /**
     * 情绪趋势分析（近7天，按日记日期）
     */
    private List<EmotionTrendItem> emotionTrend;

    /**
     * 咨询会话统计
     */
    private ConsultationStats consultationStats;

    /**
     * 用户活跃度趋势（近7天）
     */
    private List<UserActivityItem> userActivity;

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class SystemOverview {
        /** 总用户数 */
        private Long totalUsers;
        /** 活跃用户数（近7天有日记或咨询行为的去重用户数） */
        private Long activeUsers;
        /** 情绪日志总数 */
        private Long totalDiaries;
        /** 今日新增日记数 */
        private Long todayNewDiaries;
        /** 咨询会话总数 */
        private Long totalSessions;
        /** 今日新增会话数 */
        private Long todayNewSessions;
        /** 平均情绪评分（0-10，保留1位小数） */
        private Double avgMoodScore;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class EmotionTrendItem {
        /** 日期（yyyy-MM-dd） */
        private String date;
        /** 当天平均情绪评分 */
        private Double avgMoodScore;
        /** 当天记录数量 */
        private Long recordCount;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ConsultationStats {
        /** 会话总数 */
        private Long totalSessions;
        /** 平均会话时长（分钟） */
        private Double avgDurationMinutes;
        /** 近7天每日趋势 */
        private List<DailyTrendItem> dailyTrend;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class DailyTrendItem {
        /** 日期（yyyy-MM-dd） */
        private String date;
        /** 当天新增会话数 */
        private Long sessionCount;
        /** 当天参与咨询的用户数（去重） */
        private Long userCount;
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class UserActivityItem {
        /** 日期（yyyy-MM-dd） */
        private String date;
        /** 当天活跃用户数（写日记或发起咨询的去重用户数） */
        private Long activeUsers;
        /** 当天新增注册用户数 */
        private Long newUsers;
        /** 当天写日记的用户数（去重） */
        private Long diaryUsers;
        /** 当天发起咨询的用户数（去重） */
        private Long consultationUsers;
    }
}
