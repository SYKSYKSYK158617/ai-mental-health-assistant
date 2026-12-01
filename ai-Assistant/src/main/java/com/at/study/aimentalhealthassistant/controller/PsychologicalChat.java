package com.at.study.aimentalhealthassistant.controller;

import cn.hutool.json.JSONUtil;
import com.at.study.aimentalhealthassistant.AiService.PsychologicalSupportService;
import com.at.study.aimentalhealthassistant.AiService.StructOutput;
import com.at.study.aimentalhealthassistant.DTO.command.ConsultationSessionCreateDTO;
import com.at.study.aimentalhealthassistant.DTO.command.ConsultationStreamDTO;
import com.at.study.aimentalhealthassistant.DTO.response.ConsultationSessionListResponseDTO;
import com.at.study.aimentalhealthassistant.DTO.response.SessionEmotionAnalysisResponseDTO;
import com.at.study.aimentalhealthassistant.DTO.response.SessionsLastMessageResponseDTO;
import com.at.study.aimentalhealthassistant.common.PageResult;
import com.at.study.aimentalhealthassistant.common.Result;
import com.at.study.aimentalhealthassistant.common.ResultCode;
import com.at.study.aimentalhealthassistant.service.ConsultationSessionService;
import com.at.study.aimentalhealthassistant.util.JwtTokenUtil;
import com.auth0.jwt.interfaces.DecodedJWT;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import java.util.List;
import java.util.Map;


@RestController
@RequestMapping("/api/psychological-chat")
@Slf4j
public class PsychologicalChat {
    @Autowired
    private PsychologicalSupportService psychologicalSupportService;

    @Autowired
    private ConsultationSessionService consultationSessionService;

    /**
     * 创建会话
     * @param createDTO
     * @return
     */
    @PostMapping("/session/start")
    public Result<StructOutput.StreamChatSession> startSession(@Valid @RequestBody ConsultationSessionCreateDTO createDTO) {
        //获取当前登录用户的id
        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT decodedJWT = JwtTokenUtil.verifyToken(token);
        Long userId = decodedJWT.getClaim("userId").asLong();
        //调用service层方法创建会话
        StructOutput.StreamChatSession session = psychologicalSupportService.startSession(userId, createDTO);
        return Result.success(session);
    }

    /**
     * 流式返回聊天结果
     * @return
     */
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE) // 流式返回聊天结果 "text/event-stream"
    public Flux<ServerSentEvent<String>> streamChat(@Valid @RequestBody ConsultationStreamDTO streamDTO) {
        //获取当前登录用户的id
        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT decodedJWT = JwtTokenUtil.verifyToken(token);
        Long userId = decodedJWT.getClaim("userId").asLong();
        if(userId == null){
            return Flux.just(ServerSentEvent.<String>builder()
                            .event("error")
                            .data(JSONUtil.toJsonStr(Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), "用户未登录")))
                            .build()
                        );
        }

        //开始流对话
        return psychologicalSupportService.StreamPsychologicalChat(streamDTO.getSessionId(), streamDTO.getUserMessage(), streamDTO.getBaseId()).
            map(Fragment -> {
                return ServerSentEvent.<String>builder() // 构建服务器发送事件
                        .event("message")
                        .data(JSONUtil.toJsonStr(Result.success(Map.of("content", Fragment, "type", "normal"))))
                        .build();
            }).concatWith(Flux.just(ServerSentEvent.<String>builder() // 发送完成事件
                        .event("done")
                        .data("{}")
                        .build()
                ));
    }

    /**
     * 获取会话消息列表
     * @param sessionId
     * @return
     */
    @GetMapping("/sessions/{sessionId}/messages")
    public Result<List<ConsultationSessionListResponseDTO>> getSessionList(@Valid @PathVariable String sessionId){
        log.info("获取会话消息列表，会话ID：{}", sessionId);
        //调用service层方法获取会话消息列表
        List<ConsultationSessionListResponseDTO> messages = psychologicalSupportService.getSessionList(sessionId);
        return Result.success(messages);
    }

    /**
     * 分页查询会话列表
     * @param pageNum
     * @param pageSize
     * @return
     */
    @GetMapping("/sessions")
    public Result<PageResult<SessionsLastMessageResponseDTO>> pageQuerySessionsLastMessage(@RequestParam String pageNum,
                                                                                           @RequestParam String pageSize){
        log.info("分页查询会话列表，页码：{}，每页数量：{}", pageNum, pageSize);
        //调用service层方法分页查询会话列表
        PageResult<SessionsLastMessageResponseDTO> pageResult = psychologicalSupportService.pageQuerySessionsLastMessage(pageNum, pageSize, false);
        return Result.success(pageResult);
    }

    @DeleteMapping("/sessions/{sessionId}")
    public Result deleteSession(@PathVariable String sessionId){
        log.info("删除会话，会话ID：{}", sessionId);
        //调用service层方法删除会话
        psychologicalSupportService.deleteSession(sessionId);
        return Result.success();
    }

    @GetMapping("/session/{sessionId}/emotion")
    public Result<SessionEmotionAnalysisResponseDTO> getSessionEmotionAlanysis(@PathVariable String sessionId){
        log.info("获取会话情绪分析结果，会话ID：{}", sessionId);
        return Result.success(consultationSessionService.getSessionEmotionAnalysis(sessionId));
    }
}
