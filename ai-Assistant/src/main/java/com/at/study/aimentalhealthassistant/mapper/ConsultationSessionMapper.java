package com.at.study.aimentalhealthassistant.mapper;

import com.at.study.aimentalhealthassistant.entity.ConsultationSession;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ConsultationSessionMapper extends BaseMapper<ConsultationSession> {
    /**
     * 分页查询会话记录
     * @param offset 偏移量 = (pageNum - 1) * pageSize
     * @param pageSize 每页记录数
     * @param userId 用户ID，传 null 时查询所有用户的会话（管理端）
     */
    @Select("select * from consultation_session where (#{userId} is null or user_id = #{userId}) order by started_at desc limit #{offset},#{pageSize}")
    List<ConsultationSession> pageQuerySessionsLastMessage(@Param("offset") int offset, @Param("pageSize") int pageSize, Long userId);
}
