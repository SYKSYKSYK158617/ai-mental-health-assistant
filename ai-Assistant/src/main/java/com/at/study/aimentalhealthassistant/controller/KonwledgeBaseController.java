package com.at.study.aimentalhealthassistant.controller;

import com.at.study.aimentalhealthassistant.DTO.command.KnowledgeBaseCommandDTO;
import com.at.study.aimentalhealthassistant.DTO.command.KnowledgePageCommandDTO;
import com.at.study.aimentalhealthassistant.DTO.response.KnowledgeBasePageResponseDTO;
import com.at.study.aimentalhealthassistant.DTO.response.KnowledgePageResponseDTO;
import com.at.study.aimentalhealthassistant.common.PageResult;
import com.at.study.aimentalhealthassistant.common.Result;
import com.at.study.aimentalhealthassistant.service.KnowledgeBaseService;
import com.at.study.aimentalhealthassistant.service.KnowledgeService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@Slf4j
public class KonwledgeBaseController {
    @Autowired
    private KnowledgeBaseService knowledgeBaseService;

    @Autowired
    private KnowledgeService knowledgeService;

    /**
     * 创建知识库
     * @param knowledgeBaseCommandDTO
     * @return
     */
    @PostMapping("/knowledge-base")
    public Result addKnowledgeBase(@RequestBody KnowledgeBaseCommandDTO knowledgeBaseCommandDTO) {
        knowledgeBaseService.addKnowledgeBase(knowledgeBaseCommandDTO);

        return Result.success("Knowledge base added successfully");
    }

    /**
     * 分页查询知识库
     * @param page 页码
     * @param size 每页数量
     * @return
     */
    @GetMapping("/knowledge-base/page")
    public Result<PageResult<KnowledgeBasePageResponseDTO>> page(@RequestParam(defaultValue = "1") Integer page,
                                                                 @RequestParam(defaultValue = "5") Integer size) {
        PageResult<KnowledgeBasePageResponseDTO> pageResult = knowledgeBaseService.page(page, size);
        return Result.success(pageResult);
    }

    /**
     * 获取知识库文章分页列表（支持按标题/分类/状态/作者筛选）
     * @param knowledgePageCommandDTO
     * @return
     */
    @GetMapping("/knowledge-base/article/page")
    public Result<PageResult<KnowledgePageResponseDTO>> getKnowledgePage(KnowledgePageCommandDTO knowledgePageCommandDTO) {
        knowledgePageCommandDTO.setStatus("1"); // 只查询已发布的文章
        return Result.success(knowledgeService.getKnowledgePageadmin(knowledgePageCommandDTO));
    }

    /**
     * 批量添加文章到知识库（同时将文章内容分块向量化存入Redis）
     * @param baseId 知识库ID
     * @param body 包含 articleIds 列表的请求体
     * @return
     */
    @PostMapping("/knowledge-base/{baseId}/articles")
    public Result addKnowledgeArticleToBase(@PathVariable Long baseId, @RequestBody Map<String, List<String>> body) {
        List<String> articleIds = body.get("articleIds");
        knowledgeBaseService.addKnowledgeArticleToBase(baseId, articleIds);
        return Result.success();
    }

    /**
     * 删除知识库，并清空该知识库下的所有文章向量数据
     * @param baseId
     * @return
     */
    @DeleteMapping("/knowledge-base/{baseId}")
    public Result deleteKnowledgeBase(@PathVariable Long baseId) {
        knowledgeBaseService.deleteKnowledgeBase(baseId);
        return Result.success();
    }

    /**
     * 获取知识库下的文章列表
     * @param baseId
     * @return
     */
    @GetMapping("/knowledge-base/{baseId}/articles")
    public Result<List<KnowledgePageResponseDTO>> getArticlesByBaseId(@PathVariable Long baseId) {
        log.info("获取知识库下的文章列表, baseId={}", baseId);
        List<KnowledgePageResponseDTO> articles = knowledgeBaseService.getArticlesByBase(baseId);
        return Result.success(articles);
    }

    /**
     * 从知识库移除文章
     * @param baseId 知识库ID
     * @param articleId 文章ID
     * @return
     */
    @DeleteMapping("/knowledge-base/{baseId}/articles/{articleId}")
    public Result removeArticleFromBase(@PathVariable Long baseId, @PathVariable String articleId) {
        log.info("从知识库移除文章, baseId={}, articleId={}", baseId, articleId);
        knowledgeBaseService.removeArticleFromBase(baseId, articleId);
        return Result.success();
    }



}
