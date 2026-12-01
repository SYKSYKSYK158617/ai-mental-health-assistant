package com.at.study.aimentalhealthassistant.controller;

import com.at.study.aimentalhealthassistant.DTO.response.KnowledgeDetailResponseDTO;
import com.at.study.aimentalhealthassistant.DTO.response.KnowledgeResponseDTO;
import com.at.study.aimentalhealthassistant.common.PageResult;
import com.at.study.aimentalhealthassistant.common.Result;
import com.at.study.aimentalhealthassistant.service.KnowledgeService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/knowledge")
@Slf4j
public class KnowledgeController {
    @Autowired
    private KnowledgeService knowledgeService;

    /**
     * 获取知识库文章分页列表
     * @param sortField 排序字段
     * @param sortDirection 排序方向
     * @param currentPage 当前页码
     * @param size 每页数量
     * @return
     */
    //
    @GetMapping("/article/page")
    public Result<PageResult<KnowledgeResponseDTO>> getKnowledgePage(@RequestParam String sortField,
                                                              @RequestParam String sortDirection,
                                                              @RequestParam String currentPage,
                                                              @RequestParam String size) {
        log.info("sortField: {}, sortDirection: {}, currentPage: {}, size: {}", sortField, sortDirection, currentPage, size);
        return Result.success(knowledgeService.getKnowledgePage(sortField, sortDirection, currentPage, size));
    }

    @GetMapping("/article/{id}")
    public Result<KnowledgeDetailResponseDTO> getKnoledgeDetailbyId(@Valid @PathVariable String id){
        log.info("根据id查询知识库文章详情，id: {}", id);
        return Result.success(knowledgeService.getKnowledgeDetailById(id));
    }


}
