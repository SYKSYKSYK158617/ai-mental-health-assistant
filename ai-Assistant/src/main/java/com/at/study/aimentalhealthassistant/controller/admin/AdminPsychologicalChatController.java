package com.at.study.aimentalhealthassistant.controller.admin;

import com.at.study.aimentalhealthassistant.AiService.PsychologicalSupportService;
import com.at.study.aimentalhealthassistant.DTO.response.ConsultationSessionListResponseDTO;
import com.at.study.aimentalhealthassistant.DTO.response.SessionsLastMessageResponseDTO;
import com.at.study.aimentalhealthassistant.common.PageResult;
import com.at.study.aimentalhealthassistant.common.Result;
import com.at.study.aimentalhealthassistant.service.ConsultationSessionService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/psychological-chat")
@Slf4j
public class AdminPsychologicalChatController {

    @Autowired
    private PsychologicalSupportService psychologicalSupportService;

    @Autowired
    private ConsultationSessionService consultationSessionService;

    /**
     * 分页查询会话列表 **********************************
     * @param pageNum
     * @param pageSize
     * @return
     */
    @GetMapping("/admin/sessions")
    public Result<PageResult<SessionsLastMessageResponseDTO>> pageQuerySessionsLastMessage(@RequestParam String pageNum,
                                                                                           @RequestParam String pageSize,
                                                                                           @RequestParam(required = false) String emotionTag){
        log.info("分页查询会话列表，页码：{}，每页数量：{}", pageNum, pageSize);
        //调用service层方法分页查询会话列表
        PageResult<SessionsLastMessageResponseDTO> pageResult = psychologicalSupportService.pageQuerySessionsLastMessage(pageNum, pageSize, true);
        return Result.success(pageResult);
    }

    @GetMapping("/admin/sessions/{sessionId}/messages")
    public Result<List<ConsultationSessionListResponseDTO>> getSessionList(@Valid @PathVariable String sessionId){
        log.info("获取会话消息列表，会话ID：{}", sessionId);
        //调用service层方法获取会话消息列表
        List<ConsultationSessionListResponseDTO> messages = psychologicalSupportService.getSessionList(sessionId);
        return Result.success(messages);
    }



}
