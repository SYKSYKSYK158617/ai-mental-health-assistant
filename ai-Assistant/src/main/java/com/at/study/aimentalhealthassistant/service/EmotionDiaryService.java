package com.at.study.aimentalhealthassistant.service;

import com.at.study.aimentalhealthassistant.DTO.command.EmotionDiaryCommandDTO;
import com.at.study.aimentalhealthassistant.DTO.command.EmotionDiaryPageQueryCommandDTO;
import com.at.study.aimentalhealthassistant.DTO.response.EmotionDiaryPageQueryResponseDTO;
import com.at.study.aimentalhealthassistant.DTO.response.EmotionDiaryResponseDTO;
import com.at.study.aimentalhealthassistant.common.PageResult;
import com.at.study.aimentalhealthassistant.entity.EmotionDiary;
import com.at.study.aimentalhealthassistant.entity.KnowledgeArticle;
import com.at.study.aimentalhealthassistant.entity.KnowledgeCategory;
import com.at.study.aimentalhealthassistant.entity.User;
import com.at.study.aimentalhealthassistant.exception.BusinessException;
import com.at.study.aimentalhealthassistant.mapper.EmotionDiaryMapper;
import com.at.study.aimentalhealthassistant.mapper.KnowledgeArticleMapper;
import com.at.study.aimentalhealthassistant.mapper.UserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Slf4j
public class EmotionDiaryService {

    @Autowired
    private EmotionDiaryMapper emotionDiaryMapper;

    @Autowired
    private UserMapper userMapper;
    @Autowired
    private KnowledgeArticleMapper knowledgeArticleMapper;

    public void saveEmotionDiary(Long userId, EmotionDiaryCommandDTO emotionDiaryCommandDTO) {
        // 检查当天是否已记录过日记（表上有唯一约束 user_date_unique: user_id + diary_date）
        LambdaQueryWrapper<EmotionDiary> query = new LambdaQueryWrapper<>();
        query.eq(EmotionDiary::getUserId, userId)
                .eq(EmotionDiary::getDiaryDate, emotionDiaryCommandDTO.getDiaryDate());
        if (emotionDiaryMapper.selectCount(query) > 0) {
            throw new BusinessException("今天已记录过日记，请勿重复提交");
        }

        EmotionDiary entity = EmotionDiary.builder()
                .userId(userId)
                .diaryContent(emotionDiaryCommandDTO.getDiaryContent())
                .diaryDate(emotionDiaryCommandDTO.getDiaryDate())
                .dominantEmotion(emotionDiaryCommandDTO.getDominantEmotion())
                .emotionTriggers(emotionDiaryCommandDTO.getEmotionTriggers())
                .moodScore(emotionDiaryCommandDTO.getMoodScore())
                .sleepQuality(emotionDiaryCommandDTO.getSleepQuality())
                .stressLevel(emotionDiaryCommandDTO.getStressLevel())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        emotionDiaryMapper.insert(entity);
    }


    /**
     * 分页查询当前用户的日记列表
     * @param userId 用户ID
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @return
     */
    public PageResult<EmotionDiaryResponseDTO> pageEmotionDiary(Long userId, int pageNum, int pageSize) {
        //构建查询条件：只查当前用户的日记，按记录日期倒序
        LambdaQueryWrapper<EmotionDiary> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EmotionDiary::getUserId, userId)
                .orderByDesc(EmotionDiary::getDiaryDate)
                .orderByDesc(EmotionDiary::getId);

        //查询总记录数
        Long total = emotionDiaryMapper.selectCount(wrapper);

        //手动分页查询（offset = (pageNum - 1) * pageSize）
        int offset = (pageNum - 1) * pageSize;
        List<EmotionDiary> records = emotionDiaryMapper.selectList(wrapper.last("LIMIT " + offset + "," + pageSize));

        //转换为响应DTO
        List<EmotionDiaryResponseDTO> dtoList = records.stream().map(entity -> {
            EmotionDiaryResponseDTO dto = new EmotionDiaryResponseDTO();
            dto.setId(entity.getId());
            dto.setDiaryContent(entity.getDiaryContent());
            dto.setDiaryDate(entity.getDiaryDate());
            dto.setDominantEmotion(entity.getDominantEmotion());
            dto.setEmotionTriggers(entity.getEmotionTriggers());
            dto.setMoodScore(entity.getMoodScore());
            dto.setSleepQuality(entity.getSleepQuality());
            dto.setStressLevel(entity.getStressLevel());
            return dto;
        }).toList();

        int pages = (int) Math.ceil((double) total / pageSize);
        return new PageResult<>(dtoList, total, pageSize, pageNum, pages);
    }

    /**
     * 更新情绪日记
     * @param userId
     * @param id
     * @param emotionDiaryCommandDTO
     */
    public void updateEmotionDiary(Long userId, Long id, EmotionDiaryCommandDTO emotionDiaryCommandDTO) {
        EmotionDiary entity = emotionDiaryMapper.selectById(id);
        if (entity == null || !entity.getUserId().equals(userId)) {
            throw new BusinessException("日记不存在或无权限修改");
        }
        emotionDiaryMapper.update(entity, new LambdaUpdateWrapper<EmotionDiary>()
                .set(EmotionDiary::getDiaryContent, emotionDiaryCommandDTO.getDiaryContent())
                .set(EmotionDiary::getDiaryDate, emotionDiaryCommandDTO.getDiaryDate())
                .set(EmotionDiary::getDominantEmotion, emotionDiaryCommandDTO.getDominantEmotion())
                .set(EmotionDiary::getEmotionTriggers, emotionDiaryCommandDTO.getEmotionTriggers())
                .set(EmotionDiary::getMoodScore, emotionDiaryCommandDTO.getMoodScore())
                .set(EmotionDiary::getSleepQuality, emotionDiaryCommandDTO.getSleepQuality())
                .set(EmotionDiary::getStressLevel, emotionDiaryCommandDTO.getStressLevel())
                .set(EmotionDiary::getUpdatedAt, LocalDateTime.now())
                .eq(EmotionDiary::getId, id)
        );

    }

    /**
     * 删除情绪日记
     * @param userId
     * @param id
     */
    public void deleteEmotionDiary(Long userId, Long id) {
        EmotionDiary entity = emotionDiaryMapper.selectById(id);
        if (entity == null || !entity.getUserId().equals(userId)) {
            throw new BusinessException("日记不存在或无权限删除");
        }
        emotionDiaryMapper.deleteById(id);
    }


    /**
     * 分页查询所有用户的情绪日记（管理员使用）
     * @param queryDTO
     * @return
     */
    public PageResult<EmotionDiaryPageQueryResponseDTO> pageEmotionDiaryAdmin(EmotionDiaryPageQueryCommandDTO queryDTO) {
        LambdaQueryWrapper<EmotionDiary> wrapper = new LambdaQueryWrapper<>();
        log.info("管理员分页查询日记列表，查询条件：{}", queryDTO);
        //构建查询条件
        if (queryDTO.getUserId() != null) {
            wrapper.eq(EmotionDiary::getUserId, queryDTO.getUserId());
        }
        if (queryDTO.getDominantEmotion() != null) {
            wrapper.eq(EmotionDiary::getDominantEmotion, queryDTO.getDominantEmotion());
        }
        if(queryDTO.getMaxMoodScore() != null && queryDTO.getMinMoodScore() != null) {
            wrapper.between(EmotionDiary::getMoodScore, queryDTO.getMinMoodScore(), queryDTO.getMaxMoodScore());
        }
        //查询总记录数
        Long total = emotionDiaryMapper.selectCount(wrapper);

        int pageSize = Integer.parseInt(queryDTO.getSize());
        int pageNum = Integer.parseInt(queryDTO.getCurrent());

        //List<EmotionDiary> records = emotionDiaryMapper.selectList(wrapper.last("LIMIT " + offset + "," + pageSize));
        Page<EmotionDiary> page = emotionDiaryMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<EmotionDiary> records = page.getRecords();
        // 3. 批量查询分类名和作者名（避免循环内逐条查库）
        Map<Long, String> nicknameNameMap = batchAuthorNames(records);
        Map<Long, String> usernameNameMap = batchUserNames(records);

        List<EmotionDiaryPageQueryResponseDTO> diaryPageQueryResponseDTOS = records.stream()
                .map(article -> toPageDTO(article, nicknameNameMap, usernameNameMap))
                .collect(Collectors.toList());

        log.info("：第 {} 页 / 共 {} 页 / 本页 {} 条 / 总数 {}",
                pageNum, page.getPages(), diaryPageQueryResponseDTOS.size(), page.getTotal());

        //转换为响应DTO

        return new PageResult<>(diaryPageQueryResponseDTOS, total, pageSize, pageNum, (int)page.getPages());
    }

    private EmotionDiaryPageQueryResponseDTO toPageDTO(EmotionDiary article, Map<Long, String> nicknameNameMap, Map<Long, String> usernameNameMap) {
        EmotionDiaryPageQueryResponseDTO dto = new EmotionDiaryPageQueryResponseDTO();
        dto.setId(article.getId());
        dto.setUserId(article.getUserId());
        dto.setUsername(usernameNameMap.getOrDefault(article.getUserId(), ""));
        dto.setNickname(nicknameNameMap.getOrDefault(article.getUserId(), ""));
        dto.setDiaryDate(article.getDiaryDate());
        dto.setMoodScore(article.getMoodScore());
        dto.setDominantEmotion(article.getDominantEmotion());
        dto.setEmotionTriggers(article.getEmotionTriggers());
        dto.setDiaryContent(article.getDiaryContent());
        dto.setDiaryContentPreview(article.getDiaryContent().length() > 10 ? article.getDiaryContent().substring(0, 10) : article.getDiaryContent());
        dto.setSleepQuality(article.getSleepQuality());
        dto.setStressLevel(article.getStressLevel());
        dto.setCreatedAt(article.getCreatedAt());
        dto.setUpdatedAt(article.getUpdatedAt());
        dto.setAiEmotionAnalysis(article.getAiEmotionAnalysis());
        dto.setAiAnalysisUpdatedAt(article.getAiAnalysisUpdatedAt());
        dto.setHasAiEmotionAnalysis(article.getAiEmotionAnalysis() != null);
        dto.setAiAnalysisStatus("1");
        dto.setContentLength(article.getDiaryContent() != null ? article.getDiaryContent().length() : 0);
        return dto;
    }

    /** 批量查分类名：categoryId → categoryName */


    /** 批量查作者名：authorId → nickname */
    private Map<Long, String> batchAuthorNames(List<EmotionDiary> articles) {
        Map<Long, String> map = new HashMap<>();
        List<Long> authorIds = articles.stream()
                .map(EmotionDiary::getUserId)
                .filter(id -> id != null)
                .distinct()
                .collect(Collectors.toList());
        if (!authorIds.isEmpty()) {
            for (User u : userMapper.selectBatchIds(authorIds)) {
                map.put(u.getId(), u.getNickname());
            }
        }
        return map;
    }

    /** 批量查作者名：authorId → username */
    private Map<Long, String> batchUserNames(List<EmotionDiary> articles) {
        Map<Long, String> map = new HashMap<>();
        List<Long> authorIds = articles.stream()
                .map(EmotionDiary::getUserId)
                .filter(id -> id != null)
                .distinct()
                .collect(Collectors.toList());
        if (!authorIds.isEmpty()) {
            for (User u : userMapper.selectBatchIds(authorIds)) {
                map.put(u.getId(), u.getUsername());
            }
        }
        return map;
    }

    /**
     * 管理员删除情绪日记
     * @param id
     */
    public void deleteEmotionDiaryAdmin(Long id) {
        EmotionDiary entity = emotionDiaryMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException("日记不存在");
        }
        emotionDiaryMapper.deleteById(id);
    }
}
