package com.at.study.aimentalhealthassistant.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 数据看板统计 Mapper（只读统计 SQL，与具体 Mapper 解耦集中管理）
 */
@Mapper
public interface DataAnalyticsMapper {

    /**
     * 近7天情绪趋势（按日记日期分组）：平均评分、记录数、写日记用户数
     */
    @Select("select diary_date as `date`, round(avg(mood_score), 1) as avgMoodScore, count(*) as recordCount, " +
            "count(distinct user_id) as diaryUsers " +
            "from emotion_diary where diary_date >= #{startDate} " +
            "group by diary_date order by diary_date")
    List<Map<String, Object>> selectEmotionTrend(@Param("startDate") LocalDate startDate);

    /**
     * 近7天咨询趋势（按会话开始日期分组）：会话数、参与用户数
     */
    @Select("select date(started_at) as `date`, count(*) as sessionCount, count(distinct user_id) as consultationUsers " +
            "from consultation_session where started_at >= #{startDateTime} " +
            "group by date(started_at) order by date")
    List<Map<String, Object>> selectSessionTrend(@Param("startDateTime") LocalDateTime startDateTime);

    /**
     * 近7天每日新增注册用户数
     */
    @Select("select date(created_at) as `date`, count(*) as newUsers " +
            "from user where created_at >= #{startDateTime} " +
            "group by date(created_at) order by date")
    List<Map<String, Object>> selectNewUserTrend(@Param("startDateTime") LocalDateTime startDateTime);

    /**
     * 近7天每日活跃用户数（写日记或发起咨询的去重用户数）
     */
    @Select("select t.date, count(distinct t.user_id) as activeUsers from ( " +
            "select diary_date as `date`, user_id from emotion_diary " +
            "where diary_date >= #{startDate} and user_id is not null " +
            "union all " +
            "select date(started_at) as `date`, user_id from consultation_session " +
            "where started_at >= #{startDateTime} and user_id is not null " +
            ") t group by t.date order by t.date")
    List<Map<String, Object>> selectDailyActiveUserTrend(@Param("startDate") LocalDate startDate,
                                                         @Param("startDateTime") LocalDateTime startDateTime);

    /**
     * 近7天活跃用户总数（跨天去重）
     */
    @Select("select count(distinct user_id) from ( " +
            "select user_id from emotion_diary where diary_date >= #{startDate} and user_id is not null " +
            "union " +
            "select user_id from consultation_session where started_at >= #{startDateTime} and user_id is not null " +
            ") t")
    Long countActiveUsers(@Param("startDate") LocalDate startDate,
                          @Param("startDateTime") LocalDateTime startDateTime);

    /**
     * 全部日记的平均情绪评分（无数据时返回 null）
     */
    @Select("select round(avg(mood_score), 1) from emotion_diary")
    Double avgMoodScore();

    /**
     * 全部会话的平均时长（分钟，last_emotion_updated_at 为空时按当前时间估算）
     */
    @Select("select round(avg(timestampdiff(minute, started_at, coalesce(last_emotion_updated_at, now())))) " +
            "from consultation_session where started_at is not null")
    Double avgSessionDurationMinutes();
}
