package com.at.study.aimentalhealthassistant.controller.admin;


import com.at.study.aimentalhealthassistant.DTO.command.KnowledgeCommandDTO;
import com.at.study.aimentalhealthassistant.DTO.command.KnowledgePageCommandDTO;
import com.at.study.aimentalhealthassistant.DTO.response.KnowledgeCategoryResponseDTO;
import com.at.study.aimentalhealthassistant.DTO.response.KnowledgeDetailResponseDTO;
import com.at.study.aimentalhealthassistant.DTO.response.KnowledgePageResponseDTO;
import com.at.study.aimentalhealthassistant.common.PageResult;
import com.at.study.aimentalhealthassistant.common.Result;
import com.at.study.aimentalhealthassistant.service.KnowledgeService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("api/knowledge")
@Slf4j
public class AdminKnowledgeController {

    @Autowired
    private KnowledgeService knowledgeService;

    /**
     * 获取知识库分类树
     * @return
     */
    @GetMapping("/category/tree")
    public Result<List<KnowledgeCategoryResponseDTO>> getKnowledgeCategoryTree() {
        log.info("获取知识库分类树");
        List<KnowledgeCategoryResponseDTO> knowledgeCategoryTree = knowledgeService.getKnowledgeCategoryTree();
        return Result.success(knowledgeCategoryTree);
    }

    /**
     * 管理端获取知识库文章分页列表（支持按标题/分类/状态/作者筛选）
     * 路径带 /admin 前缀，避免与前台用户端 KnowledgeController 的 /article/page 路由冲突
     * @param knowledgePageCommandDTO 筛选与分页参数（GET 查询参数自动绑定）
     * @return
     */
    @GetMapping("/admin/article/page")
    public Result<PageResult<KnowledgePageResponseDTO>> getKnowledgePage(KnowledgePageCommandDTO knowledgePageCommandDTO) {
        log.info("获取知识库文章分页列表, 参数: {}", knowledgePageCommandDTO);
        return Result.success(knowledgeService.getKnowledgePageadmin(knowledgePageCommandDTO));
    }

    @PostMapping("/article")
    public Result addKnowledgeArticle(@Valid @RequestBody KnowledgeCommandDTO knowledgeCommandDTO) {
        log.info("添加知识库文章");
        knowledgeService.addKnowledgeArticle(knowledgeCommandDTO);
        return Result.success();
    }

    /**
     * 更新知识库文章状态
     * 前端以 JSON body 传 { "status": 1 }，用 @RequestBody 接收
     * @param id 文章 I
     * @return
     */
    @PutMapping("/article/{id}/status")
    public Result updateKnowledgeArticleStatus(@PathVariable String id, @RequestBody Map<String, Object> body) {
        Integer status = (Integer) body.get("status");
        log.info("更新知识库文章状态, id={}, status={}", id, status);
        knowledgeService.updateKnowledgeArticleStatus(id, status);
        return Result.success();
    }

    /**
     * 获得文章详情
     * @param id
     * @return
     */
    @GetMapping("/admin/article/{id}")
    public Result<KnowledgeDetailResponseDTO> getKnowledgeArticleDetail(@PathVariable String id) {
        log.info("获取知识库文章详情, id={}", id);
        KnowledgeDetailResponseDTO knowledgeDetailResponseDTO = knowledgeService.getKnowledgeDetailById(id);
        return Result.success(knowledgeDetailResponseDTO);
    }

    @PutMapping("/article/{id}")
    public Result updateKnowledgeArticle(@PathVariable String id, @Valid @RequestBody KnowledgeCommandDTO knowledgeCommandDTO) {
        log.info("更新知识库文章, id={}", id);
        knowledgeService.updateKnowledgeArticle(id, knowledgeCommandDTO);
        return Result.success();
    }

    @DeleteMapping("/article/{id}")
    public Result deleteKnowledgeArticle(@PathVariable String id) {
        log.info("删除知识库文章, id={}", id);
        knowledgeService.deleteKnowledgeArticle(id);
        return Result.success();
    }


}
