package com.at.study.aimentalhealthassistant.service;

import com.at.study.aimentalhealthassistant.DTO.response.DataAnalyticsOverviewResponseDTO;
import com.at.study.aimentalhealthassistant.entity.ConsultationSession;
import com.at.study.aimentalhealthassistant.entity.EmotionDiary;
import com.at.study.aimentalhealthassistant.mapper.ConsultationSessionMapper;
import com.at.study.aimentalhealthassistant.mapper.DataAnalyticsMapper;
import com.at.study.aimentalhealthassistant.mapper.EmotionDiaryMapper;
import com.at.study.aimentalhealthassistant.mapper.UserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class DataAnalyticsService {

    /** 统计最近天数（含今天） */
    private static final int RECENT_DAYS = 7;
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    @Autowired
    private DataAnalyticsMapper dataAnalyticsMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private EmotionDiaryMapper emotionDiaryMapper;

    @Autowired
    private ConsultationSessionMapper consultationSessionMapper;

    public DataAnalyticsOverviewResponseDTO getOverview() {
        LocalDate today = LocalDate.now();
        LocalDate startDate = today.minusDays(RECENT_DAYS - 1L);
        LocalDateTime startDateTime = startDate.atStartOfDay();

        DataAnalyticsOverviewResponseDTO result = new DataAnalyticsOverviewResponseDTO();
        result.setSystemOverview(buildSystemOverview(today, startDate, startDateTime));
        result.setEmotionTrend(buildEmotionTrend(startDate));
        result.setConsultationStats(buildConsultationStats(startDateTime));
        result.setUserActivity(buildUserActivity(startDate, startDateTime));
        return result;
    }

    /**
     * 顶部概览卡片
     */
    private DataAnalyticsOverviewResponseDTO.SystemOverview buildSystemOverview(LocalDate today,
                                                                                LocalDate startDate,
                                                                                LocalDateTime startDateTime) {
        DataAnalyticsOverviewResponseDTO.SystemOverview so = new DataAnalyticsOverviewResponseDTO.SystemOverview();
        so.setTotalUsers(userMapper.selectCount(null));
        so.setTotalDiaries(emotionDiaryMapper.selectCount(null));
        so.setTotalSessions(consultationSessionMapper.selectCount(null));
        so.setTodayNewDiaries(emotionDiaryMapper.selectCount(
                new LambdaQueryWrapper<EmotionDiary>().ge(EmotionDiary::getCreatedAt, today.atStartOfDay())));
        so.setTodayNewSessions(consultationSessionMapper.selectCount(
                new LambdaQueryWrapper<ConsultationSession>().ge(ConsultationSession::getStartedAt, today.atStartOfDay())));
        so.setActiveUsers(nvl(dataAnalyticsMapper.countActiveUsers(startDate, startDateTime)));
        Double avgMoodScore = dataAnalyticsMapper.avgMoodScore();
        so.setAvgMoodScore(avgMoodScore == null ? 0.0 : avgMoodScore);
        return so;
    }

    /**
     * 情绪趋势：近7天每天的平均评分与记录数量（无数据的天补0，保证 x 轴连续）
     */
    private List<DataAnalyticsOverviewResponseDTO.EmotionTrendItem> buildEmotionTrend(LocalDate startDate) {
        Map<String, Map<String, Object>> dataMap = groupByDate(
                dataAnalyticsMapper.selectEmotionTrend(startDate));
        List<DataAnalyticsOverviewResponseDTO.EmotionTrendItem> list = new ArrayList<>();
        LocalDate cursor = startDate;
        for (int i = 0; i < RECENT_DAYS; i++) {
            String date = cursor.format(DATE_FMT);
            Map<String, Object> row = dataMap.get(date);
            list.add(new DataAnalyticsOverviewResponseDTO.EmotionTrendItem(
                    date,
                    row == null ? 0.0 : toDouble(row.get("avgMoodScore")),
                    row == null ? 0L : toLong(row.get("recordCount"))));
            cursor = cursor.plusDays(1);
        }
        return list;
    }

    /**
     * 咨询会话统计：总数、平均时长、近7天每日趋势
     */
    private DataAnalyticsOverviewResponseDTO.ConsultationStats buildConsultationStats(LocalDateTime startDateTime) {
        DataAnalyticsOverviewResponseDTO.ConsultationStats stats = new DataAnalyticsOverviewResponseDTO.ConsultationStats();
        stats.setTotalSessions(consultationSessionMapper.selectCount(null));
        Double avgDuration = dataAnalyticsMapper.avgSessionDurationMinutes();
        stats.setAvgDurationMinutes(avgDuration == null ? 0.0 : avgDuration);

        Map<String, Map<String, Object>> dataMap = groupByDate(
                dataAnalyticsMapper.selectSessionTrend(startDateTime));
        List<DataAnalyticsOverviewResponseDTO.DailyTrendItem> dailyTrend = new ArrayList<>();
        LocalDate cursor = LocalDate.now().minusDays(RECENT_DAYS - 1L);
        for (int i = 0; i < RECENT_DAYS; i++) {
            String date = cursor.format(DATE_FMT);
            Map<String, Object> row = dataMap.get(date);
            dailyTrend.add(new DataAnalyticsOverviewResponseDTO.DailyTrendItem(
                    date,
                    row == null ? 0L : toLong(row.get("sessionCount")),
                    row == null ? 0L : toLong(row.get("consultationUsers"))));
            cursor = cursor.plusDays(1);
        }
        stats.setDailyTrend(dailyTrend);
        return stats;
    }

    /**
     * 用户活跃度趋势：活跃用户（日记+咨询去重）、新增用户、日记用户、咨询用户
     */
    private List<DataAnalyticsOverviewResponseDTO.UserActivityItem> buildUserActivity(LocalDate startDate,
                                                                                      LocalDateTime startDateTime) {
        Map<String, Map<String, Object>> activeMap = groupByDate(
                dataAnalyticsMapper.selectDailyActiveUserTrend(startDate, startDateTime));
        Map<String, Map<String, Object>> newUsersMap = groupByDate(
                dataAnalyticsMapper.selectNewUserTrend(startDateTime));
        Map<String, Map<String, Object>> emotionMap = groupByDate(
                dataAnalyticsMapper.selectEmotionTrend(startDate));
        Map<String, Map<String, Object>> sessionMap = groupByDate(
                dataAnalyticsMapper.selectSessionTrend(startDateTime));

        List<DataAnalyticsOverviewResponseDTO.UserActivityItem> list = new ArrayList<>();
        LocalDate cursor = startDate;
        for (int i = 0; i < RECENT_DAYS; i++) {
            String date = cursor.format(DATE_FMT);
            Map<String, Object> active = activeMap.get(date);
            Map<String, Object> newUser = newUsersMap.get(date);
            Map<String, Object> emotion = emotionMap.get(date);
            Map<String, Object> session = sessionMap.get(date);
            list.add(new DataAnalyticsOverviewResponseDTO.UserActivityItem(
                    date,
                    active == null ? 0L : toLong(active.get("activeUsers")),
                    newUser == null ? 0L : toLong(newUser.get("newUsers")),
                    emotion == null ? 0L : toLong(emotion.get("diaryUsers")),
                    session == null ? 0L : toLong(session.get("consultationUsers"))));
            cursor = cursor.plusDays(1);
        }
        return list;
    }

    /**
     * 将 SQL 分组结果按日期字符串转为 Map，便于补零遍历
     */
    private Map<String, Map<String, Object>> groupByDate(List<Map<String, Object>> rows) {
        return rows.stream().collect(Collectors.toMap(
                row -> String.valueOf(row.get("date")),
                Function.identity(),
                (a, b) -> a));
    }

    private Long toLong(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : 0L;
    }

    private Double toDouble(Object value) {
        return value instanceof Number ? ((Number) value).doubleValue() : 0.0;
    }

    private Long nvl(Long value) {
        return value == null ? 0L : value;
    }
}
