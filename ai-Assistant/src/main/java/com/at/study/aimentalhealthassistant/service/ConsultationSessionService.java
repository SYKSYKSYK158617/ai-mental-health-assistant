package com.at.study.aimentalhealthassistant.service;

import cn.hutool.core.date.DateUnit;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import com.at.study.aimentalhealthassistant.DTO.command.ConsultationSessionCreateDTO;
import com.at.study.aimentalhealthassistant.DTO.response.SessionEmotionAnalysisResponseDTO;
import com.at.study.aimentalhealthassistant.DTO.response.SessionsLastMessageResponseDTO;
import com.at.study.aimentalhealthassistant.common.PageResult;
import com.at.study.aimentalhealthassistant.entity.ConsultationMessage;
import com.at.study.aimentalhealthassistant.entity.ConsultationSession;
import com.at.study.aimentalhealthassistant.entity.User;
import com.at.study.aimentalhealthassistant.mapper.ConsultationMessageMapper;
import com.at.study.aimentalhealthassistant.mapper.ConsultationSessionMapper;
import com.at.study.aimentalhealthassistant.mapper.UserMapper;
import com.at.study.aimentalhealthassistant.util.JwtTokenUtil;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ConsultationSessionService {
    private static final Logger log = LoggerFactory.getLogger(ConsultationSessionService.class);
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private ConsultationSessionMapper consultationSessionMapper;
    @Autowired
    private ConsultationMessageMapper consultationMessageMapper;

    public ConsultationSession createSession(Long userId, ConsultationSessionCreateDTO createDTO) {
        //验证userId是否存在
        User user = userMapper.selectById(userId);
        if(user != null){
            //创建会话
            ConsultationSession session = ConsultationSession.builder()
                    .userId(userId)
                    .startedAt(LocalDateTime.now())
                    .sessionTitle(createDTO.getSessionTitle())
                    .build();
            //如果会话标题为空
            if(StrUtil.isBlank(session.getSessionTitle())){
                session.setSessionTitle("AI助手" + DateUtil.format(LocalDateTime.now(), "yyyy-MM-dd HH:mm"));
            }

            //插入记录
            consultationSessionMapper.insert(session);
            return session;
        }
        return null;
    }

    /**
     * 分页查询会话列表
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @param queryAllUser true=查询所有用户的会话（管理端），false=仅查询当前登录用户的会话（用户端）
     */
    public PageResult<SessionsLastMessageResponseDTO> pageQuerySessionsLastMessage(int pageNum, int pageSize, boolean queryAllUser) {
        // 分页查询会话记录（offset = (pageNum - 1) * pageSize）
        int offset = (pageNum - 1) * pageSize;
        // 管理端查询所有用户的会话；用户端按当前登录用户过滤
        Long userId = null;
        if (!queryAllUser) {
            //获得用户Id
            String token = JwtTokenUtil.getCurrentToken();
            DecodedJWT decodedJWT = JwtTokenUtil.verifyToken(token);
            userId = decodedJWT.getClaim("userId").asLong();
        }
        List<ConsultationSession> sessions = consultationSessionMapper.pageQuerySessionsLastMessage(offset, pageSize, userId);

        if (sessions.isEmpty()) {
            return new PageResult<>(Collections.emptyList(), 0, pageSize, pageNum, 0);
        }

        // 收集所有 sessionId 和 userId
        List<Long> sessionIds = sessions.stream().map(ConsultationSession::getId).toList();
        Set<Long> userIds = sessions.stream().map(ConsultationSession::getUserId).collect(Collectors.toSet());

        // ===== 批量查询用户信息（1 次查询替代 N 次） =====
        List<User> users = userMapper.selectBatchIds(userIds);
        Map<Long, String> userNicknameMap = users.stream()
                .collect(Collectors.toMap(User::getId, u -> u.getNickname() != null ? u.getNickname() : u.getUsername()));

        // ===== 批量查询消息数据（1 次查询替代 2N 次） =====
        List<ConsultationMessage> allMessages = consultationMessageMapper.selectList(
                new LambdaQueryWrapper<ConsultationMessage>().in(ConsultationMessage::getSessionId, sessionIds));
        Map<Long, List<ConsultationMessage>> messagesBySession = allMessages.stream()
                .collect(Collectors.groupingBy(ConsultationMessage::getSessionId));

        // 构建 DTO 列表
        List<SessionsLastMessageResponseDTO> dtoList = new ArrayList<>();
        for (ConsultationSession session : sessions) {
            SessionsLastMessageResponseDTO dto = new SessionsLastMessageResponseDTO();
            dto.setId(session.getId());
            dto.setUserId(session.getUserId());
            dto.setSessionTitle(session.getSessionTitle());
            dto.setStartedAt(session.getStartedAt());

            // 计算会话持续时间（空值保护：lastEmotionUpdatedAt 可能为 null）
            LocalDateTime endTime = session.getLastEmotionUpdatedAt() != null
                    ? session.getLastEmotionUpdatedAt()
                    : LocalDateTime.now();
            long minutes = LocalDateTimeUtil.between(session.getStartedAt(), endTime, DateUnit.MINUTE.toChronoUnit());
            dto.setDurationMinutes(minutes > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) minutes);

            // 设置用户昵称
            dto.setUserNickname(userNicknameMap.getOrDefault(session.getUserId(), "未知用户"));

            // 从批量查询结果中获取消息统计
            List<ConsultationMessage> sessionMessages = messagesBySession.getOrDefault(session.getId(), Collections.emptyList());
            dto.setMessageCount(sessionMessages.size());

            // 最后一条消息（取 ID 最大的一条）
            sessionMessages.stream()
                    .max(Comparator.comparing(ConsultationMessage::getId))
                    .ifPresent(lastMsg -> {
                        dto.setLastMessageContent(lastMsg.getContent());
                        dto.setLastMessageTime(lastMsg.getCreatedAt());
                    });

            dtoList.add(dto);
        }

        // 查询总记录数用于分页
        Long total = consultationSessionMapper.selectCount(null);
        int pages = (int) Math.ceil((double) total / pageSize);

        return new PageResult<>(dtoList, total, pageSize, pageNum, pages);
    }

    public void deleteSession(Long dbSessionId) {
        //首先通过会话id删除所有消息数据
        LambdaQueryWrapper<ConsultationMessage> messageWrapper = new LambdaQueryWrapper<>();
        messageWrapper.eq(ConsultationMessage::getSessionId, dbSessionId);
        consultationMessageMapper.delete(messageWrapper);
        //删除会话记录
        consultationSessionMapper.deleteById(dbSessionId);

    }

    //{"icon": "🤔", "label": "求知", "keywords": ["建议", "求知", "准备", "规划", "咨询"],
    // "riskLevel": 0, "timestamp": 1719216000000, "isNegative": false, "suggestion": "很高兴能为你提供读研建议",
    // "emotionScore": 45, "primaryEmotion": "思考", "riskDescription": "情绪稳定",
    // "improvementSuggestions": ["列出具体问题清单", "咨询学长学姐经验", "规划研究方向", "制定学习计划"]}

    public SessionEmotionAnalysisResponseDTO getSessionEmotionAnalysis(String sessionId) {

        //Long dbSessionId = Long.parseLong(sessionId);
        //查询会话记录中的last_emotion_analysis
        Long dbSessionId = extractSessionId(sessionId);
        if(dbSessionId == null) {
            throw new RuntimeException("会话ID格式不正确");
        }
        ConsultationSession session = consultationSessionMapper.selectById(dbSessionId);
        if(session == null) {
            throw new RuntimeException("会话不存在");
        }
        String lastEmotionAnalysisJson = session.getLastEmotionAnalysis();

        if (StrUtil.isBlank(lastEmotionAnalysisJson)) {
            // 返回默认结构而非null，避免前端 currentEmotion=null 导致模板渲染报错
            return SessionEmotionAnalysisResponseDTO.builder()
                    .primaryEmotion("无")
                    .emotionScore(50)
                    .isNegative(false)
                    .riskLevel(0)
                    .riskDescription("情绪稳定")
                    .suggestion("情绪状态平稳，继续保持")
                    .improvementSuggestions(new String[0])
                    .build();
        }

        JSONObject jsonObject = new JSONObject(lastEmotionAnalysisJson);
        log.info("会话情绪分析数据：{}", jsonObject.toString());


        return SessionEmotionAnalysisResponseDTO.builder()
                .primaryEmotion(jsonObject.getStr("primaryEmotion"))
                .improvementSuggestions(jsonObject.getJSONArray("improvementSuggestions").toArray(new String[0]))
                .suggestion(jsonObject.getStr("suggestion"))
                .riskDescription(jsonObject.getStr("riskDescription"))
                .riskLevel(jsonObject.getInt("riskLevel"))
                .emotionScore(jsonObject.getInt("emotionScore"))
                .isNegative(jsonObject.getBool("isNegative"))
                .build();


    }

    //获取参数中的sessionId
    public Long extractSessionId(String sessionId) {
        if(sessionId != null && sessionId.startsWith("session_")) {
            String idStr = sessionId.substring ("session_".length());

            return Long.parseLong(idStr);
        }
        return null;
    }
}
