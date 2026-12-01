package com.at.study.aimentalhealthassistant.controller.admin;

import com.at.study.aimentalhealthassistant.DTO.command.EmotionDiaryPageQueryCommandDTO;
import com.at.study.aimentalhealthassistant.DTO.response.EmotionDiaryPageQueryResponseDTO;
import com.at.study.aimentalhealthassistant.common.PageResult;
import com.at.study.aimentalhealthassistant.common.Result;
import com.at.study.aimentalhealthassistant.service.EmotionDiaryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/emotion-diary")
@Slf4j
public class AdminEmotionDiaryController {

    @Autowired
    private EmotionDiaryService emotionDiaryService;

    @GetMapping("/admin/page")
    public Result<PageResult<EmotionDiaryPageQueryResponseDTO>> pageEmotionDiary(EmotionDiaryPageQueryCommandDTO queryDTO) {
        log.info("分页查询日记列表，查询条件：{}", queryDTO);

        PageResult<EmotionDiaryPageQueryResponseDTO> emotionDiaryPageQueryResponseDTOPageResult = emotionDiaryService.pageEmotionDiaryAdmin(queryDTO);

        return Result.success(emotionDiaryPageQueryResponseDTOPageResult); //
    }

    @DeleteMapping("/admin/{id}")
    public Result deleteEmotionDiary(@PathVariable Long id) {
        log.info("删除日记，ID：{}", id);
        emotionDiaryService.deleteEmotionDiaryAdmin(id);
        return Result.success();

    }
}
