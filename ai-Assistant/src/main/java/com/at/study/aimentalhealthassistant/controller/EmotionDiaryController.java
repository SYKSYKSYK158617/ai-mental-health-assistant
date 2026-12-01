package com.at.study.aimentalhealthassistant.controller;


import com.at.study.aimentalhealthassistant.DTO.command.EmotionDiaryCommandDTO;
import com.at.study.aimentalhealthassistant.DTO.response.EmotionDiaryResponseDTO;
import com.at.study.aimentalhealthassistant.common.PageResult;
import com.at.study.aimentalhealthassistant.common.Result;
import com.at.study.aimentalhealthassistant.service.EmotionDiaryService;
import com.at.study.aimentalhealthassistant.util.JwtTokenUtil;
import com.auth0.jwt.interfaces.DecodedJWT;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/emotion-diary")
@Slf4j
public class EmotionDiaryController {

    @Resource
    private EmotionDiaryService emotionDiaryService;

    /**
     * 新增情绪日记
     * @param emotionDiaryCommandDTO
     * @return
     */
    @PostMapping("/add")
    public Result<String> addEmotionDiary(@Valid @RequestBody EmotionDiaryCommandDTO emotionDiaryCommandDTO) {
        log.info("Received emotion diary data: {}", emotionDiaryCommandDTO);
        //获取当前登录用户的id
        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT decodedJWT = JwtTokenUtil.verifyToken(token);
        Long userId = decodedJWT.getClaim("userId").asLong();
        // 这里可以调用服务层的方法来处理情绪日记的保存逻辑
        emotionDiaryService.saveEmotionDiary(userId, emotionDiaryCommandDTO);
        return Result.success("情绪日记保存成功");
    }

    /**
     * 分页查询当前用户的日记列表
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @return
     */
    @GetMapping("/page")
    public Result<PageResult<EmotionDiaryResponseDTO>> pageEmotionDiary(@RequestParam(defaultValue = "1") int pageNum,
                                                                        @RequestParam(defaultValue = "6") int pageSize) {
        log.info("分页查询日记列表，页码：{}，每页数量：{}", pageNum, pageSize);
        //获取当前登录用户的id
        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT decodedJWT = JwtTokenUtil.verifyToken(token);
        Long userId = decodedJWT.getClaim("userId").asLong();
        PageResult<EmotionDiaryResponseDTO> pageResult = emotionDiaryService.pageEmotionDiary(userId, pageNum, pageSize);
        return Result.success(pageResult);
    }

    @PutMapping("{id}")
    public Result<String> updateEmotionDiary(@PathVariable Long id, @Valid @RequestBody EmotionDiaryCommandDTO emotionDiaryCommandDTO) {
        log.info("更新情绪日记，id：{}，数据：{}", id, emotionDiaryCommandDTO);
        //获取当前登录用户的id
        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT decodedJWT = JwtTokenUtil.verifyToken(token);
        Long userId = decodedJWT.getClaim("userId").asLong();
        emotionDiaryService.updateEmotionDiary(userId, id, emotionDiaryCommandDTO);
        return Result.success("情绪日记更新成功");
    }

    @DeleteMapping("{id}")
    public Result<String> deleteEmotionDiary(@PathVariable Long id) {
        log.info("删除情绪日记，id：{}", id);
        //获取当前登录用户的id
        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT decodedJWT = JwtTokenUtil.verifyToken(token);
        Long userId = decodedJWT.getClaim("userId").asLong();
        emotionDiaryService.deleteEmotionDiary(userId, id);
        return Result.success("情绪日记删除成功");
    }
}
