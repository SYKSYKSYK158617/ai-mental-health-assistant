package com.at.study.aimentalhealthassistant.service;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.json.JSONUtil;
import com.at.study.aimentalhealthassistant.DTO.command.KnowledgeCommandDTO;
import com.at.study.aimentalhealthassistant.DTO.command.KnowledgePageCommandDTO;
import com.at.study.aimentalhealthassistant.DTO.response.KnowledgeCategoryResponseDTO;
import com.at.study.aimentalhealthassistant.DTO.response.KnowledgeDetailResponseDTO;
import com.at.study.aimentalhealthassistant.DTO.response.KnowledgePageResponseDTO;
import com.at.study.aimentalhealthassistant.DTO.response.KnowledgeResponseDTO;
import com.at.study.aimentalhealthassistant.common.PageResult;
import com.at.study.aimentalhealthassistant.common.ResultCode;
import com.at.study.aimentalhealthassistant.entity.KnowledgeArticle;
import com.at.study.aimentalhealthassistant.entity.KnowledgeBaseArticle;
import com.at.study.aimentalhealthassistant.entity.KnowledgeCategory;
import com.at.study.aimentalhealthassistant.entity.User;
import com.at.study.aimentalhealthassistant.exception.BusinessException;
import com.at.study.aimentalhealthassistant.mapper.*;
import com.at.study.aimentalhealthassistant.util.JwtTokenUtil;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 知识库服务。
 * <p>
 * AI 智能推荐路径已迁移至 {@link UltimateAiRecommendService}（组合策略：缓存 + 紧急分析 + 定时增量 + 定时全量）。
 * 本类仅负责：默认排序分页、文章详情查询、以及 DTO 转换。
 */
@Service
@Slf4j
public class KnowledgeService {

    @Autowired
    private KnowledgeArticleMapper knowledgeArticleMapper;

    @Autowired
    private KnowledgeCategoryMapper knowledgeCategoryMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private UltimateAiRecommendService ultimateAiRecommendService;

    @Autowired
    private KnowledgeBaseService knowledgeBaseService;

    /**
     * 知识库分页列表。
     * <ul>
     *   <li>sortField=readCount → AI 智能推荐（委托 UltimateAiRecommendService）</li>
     *   <li>其他 → 按创建时间倒序</li>
     * </ul>
     */
    public PageResult<KnowledgeResponseDTO> getKnowledgePage(String sortField, String sortDirection,
                                                              String currentPage, String size) {
        int pageNum = Integer.parseInt(currentPage);
        int pageSize = Integer.parseInt(size);

        if ("readCount".equals(sortField)) {
            return ultimateAiRecommendService.getAiRecommendPage(pageNum, pageSize);
        } else {
            return getLatestPage(pageNum, pageSize);
        }
    }

    /** 按创建时间倒序分页查询已发布文章（默认路径） */
    private PageResult<KnowledgeResponseDTO> getLatestPage(int pageNum, int pageSize) {
        int offset = (pageNum - 1) * pageSize;
        List<KnowledgeArticle> articles = knowledgeArticleMapper.selectPublishedByCreatedAtDesc(offset, pageSize);
        long total = knowledgeArticleMapper.countPublished();
        int pages = (int) Math.ceil((double) total / pageSize);

        List<KnowledgeResponseDTO> dtoList = articles.stream()
                .map(this::toDTO)
                .collect(Collectors.toList());

        return new PageResult<>(dtoList, total, pageSize, pageNum, pages);
    }

    /** 根据 ID 查询文章详情（包含正文内容） */
    public KnowledgeDetailResponseDTO getKnowledgeDetailById(String id) {
        KnowledgeArticle article = knowledgeArticleMapper.selectById(id);
        KnowledgeDetailResponseDTO dto = new KnowledgeDetailResponseDTO();
        if (article != null) {
            dto.setId(article.getId());
            dto.setCategoryId(article.getCategoryId());

            // 根据分类 id 查询分类名称
            LambdaQueryWrapper<KnowledgeCategory> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(KnowledgeCategory::getId, article.getCategoryId());
            KnowledgeCategory category = knowledgeCategoryMapper.selectOne(queryWrapper);
            dto.setCategoryName(category != null ? category.getCategoryName() : "");

            dto.setTitle(article.getTitle());
            dto.setSummary(article.getSummary());
            dto.setContent(article.getContent());
            dto.setCoverImage(article.getCoverImage());
            dto.setTags(article.getTags());
            dto.setTagArray(article.getTags() != null ? article.getTags().split(",") : new String[0]);
            dto.setAuthorId(article.getAuthorId());

            // 根据作者 id 查询作者名称
            if (article.getAuthorId() != null) {
                LambdaQueryWrapper<User> userQueryWrapper = new LambdaQueryWrapper<>();
                userQueryWrapper.eq(User::getId, article.getAuthorId());
                User author = userMapper.selectOne(userQueryWrapper);
                dto.setAuthorName(author != null ? author.getNickname() : "");
            }

            dto.setReadCount(article.getReadCount() + 1); // 阅读量 +1
            knowledgeArticleMapper.updateReadCount(article.getId(), 1); // 更新数据库中的阅读量
            dto.setStatus(article.getStatus());
            if (article.getStatus() != null) {
                dto.setStatusText(article.getStatus() == 1 ? "已发布" : "草稿");
            }
            dto.setIsFavorited(false);
            dto.setPublishedAt(article.getPublishedAt());
            dto.setCreatedAt(article.getCreatedAt());
            dto.setUpdatedAt(article.getUpdatedAt());
        }
        return dto;
    }

    // ===================== Entity → DTO 转换 =====================

    private KnowledgeResponseDTO toDTO(KnowledgeArticle article) {
        KnowledgeResponseDTO dto = new KnowledgeResponseDTO();
        dto.setId(article.getId());
        dto.setCategoryId(article.getCategoryId());
        dto.setTitle(article.getTitle());
        dto.setSummary(article.getSummary());
        dto.setCoverImage(article.getCoverImage());
        dto.setTags(article.getTags());
        dto.setAuthorId(article.getAuthorId());
        dto.setReadCount(article.getReadCount());
        dto.setStatus(article.getStatus());
        dto.setIsFavorited(false);
        if (article.getStatus() != null) {
            dto.setStatusText(article.getStatus() == 1 ? "已发布" : "草稿");
        }
        if (article.getPublishedAt() != null) dto.setPublishedAt(article.getPublishedAt().toString());
        if (article.getCreatedAt() != null) dto.setCreatedAt(article.getCreatedAt().toString());
        if (article.getUpdatedAt() != null) dto.setUpdatedAt(article.getUpdatedAt().toString());
        return dto;
    }

    /**
     * 获取知识库分类树。
     * @return
     */
    public List<KnowledgeCategoryResponseDTO> getKnowledgeCategoryTree() {
        List<KnowledgeCategory> categories = knowledgeCategoryMapper.selectAll();

        return categories.stream()
                .map(category -> {
                    KnowledgeCategoryResponseDTO dto = new KnowledgeCategoryResponseDTO();
                    dto.setId(category.getId());
                    dto.setCategoryName(category.getCategoryName());
                    dto.setDescription(category.getDescription());
                    dto.setSortOrder(category.getSortOrder());
                    dto.setStatus(category.getStatus());
                    if (category.getStatus() != null) {
                        dto.setStatusText(category.getStatus() == 1 ? "启用" : "禁用");
                    }
                    // 查询该分类下的文章数量
                    int articleCount = knowledgeArticleMapper.countByCategoryId(category.getId());
                    dto.setArticleCount(articleCount);
                    if (category.getCreatedAt() != null) dto.setCreatedAt(category.getCreatedAt().toString());
                    if (category.getUpdatedAt() != null) dto.setUpdatedAt(category.getUpdatedAt().toString());
                    return dto;
                })
                .collect(Collectors.toList());

    }


    /**
     * 管理端文章分页列表（支持按标题/分类/状态/作者昵称筛选）。
     * @param knowledgePageCommandDTO 筛选与分页参数
     * @return 分页结果（含分类名、作者名）
     */
    public PageResult<KnowledgePageResponseDTO> getKnowledgePageadmin(KnowledgePageCommandDTO knowledgePageCommandDTO) {
        int pageNum = Integer.parseInt(knowledgePageCommandDTO.getCurrentPage());
        int pageSize = Integer.parseInt(knowledgePageCommandDTO.getSize());

        // 1. 按作者昵称模糊搜索 → 先查出匹配的作者 ID 列表
        List<Long> authorIds = null;
        if (knowledgePageCommandDTO.getAuthorName() != null && !knowledgePageCommandDTO.getAuthorName().isBlank()) {
            LambdaQueryWrapper<User> userWrapper = new LambdaQueryWrapper<>();
            userWrapper.like(User::getNickname, knowledgePageCommandDTO.getAuthorName());
            authorIds = userMapper.selectList(userWrapper).stream()
                    .map(User::getId)
                    .collect(Collectors.toList());
            if (authorIds.isEmpty()) {
                // 没有匹配的作者，直接返回空页
                return new PageResult<>(new ArrayList<>(), 0, pageSize, pageNum, 0);
            }
        }

        // 2. 组装文章筛选条件并分页查询
        Integer status = (knowledgePageCommandDTO.getStatus() != null && !knowledgePageCommandDTO.getStatus().isBlank())
                ? Integer.valueOf(knowledgePageCommandDTO.getStatus()) : null;

        LambdaQueryWrapper<KnowledgeArticle> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(isNotBlank(knowledgePageCommandDTO.getTitle()), KnowledgeArticle::getTitle, knowledgePageCommandDTO.getTitle())
                .eq(isNotBlank(knowledgePageCommandDTO.getCategoryId()), KnowledgeArticle::getCategoryId, knowledgePageCommandDTO.getCategoryId())
                .eq(status != null, KnowledgeArticle::getStatus, status)
                .in(authorIds != null, KnowledgeArticle::getAuthorId, authorIds)
                .orderByDesc(KnowledgeArticle::getCreatedAt);

        Page<KnowledgeArticle> page = knowledgeArticleMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<KnowledgeArticle> articles = page.getRecords();

        // 3. 批量查询分类名和作者名（避免循环内逐条查库）
        Map<String, String> categoryNameMap = batchCategoryNames(articles);
        Map<Long, String> authorNameMap = batchAuthorNames(articles);

        // 4. Entity → DTO
        List<KnowledgePageResponseDTO> dtoList = articles.stream()
                .map(article -> toPageDTO(article, categoryNameMap, authorNameMap))
                .collect(Collectors.toList());

        log.info("管理端文章分页查询：第 {} 页 / 共 {} 页 / 本页 {} 条 / 总数 {}",
                pageNum, page.getPages(), dtoList.size(), page.getTotal());

        return new PageResult<>(dtoList, page.getTotal(), pageSize, pageNum, (int) page.getPages());
    }

    /** 批量查分类名：categoryId → categoryName */
    private Map<String, String> batchCategoryNames(List<KnowledgeArticle> articles) {
        Map<String, String> map = new HashMap<>();
        List<String> categoryIds = articles.stream()
                .map(KnowledgeArticle::getCategoryId)
                .filter(id -> id != null && !id.isBlank())
                .distinct()
                .collect(Collectors.toList());
        if (!categoryIds.isEmpty()) {
            for (KnowledgeCategory c : knowledgeCategoryMapper.selectBatchIds(categoryIds)) {
                map.put(c.getId(), c.getCategoryName());
            }
        }
        return map;
    }

    /** 批量查作者名：authorId → nickname */
    private Map<Long, String> batchAuthorNames(List<KnowledgeArticle> articles) {
        Map<Long, String> map = new HashMap<>();
        List<Long> authorIds = articles.stream()
                .map(KnowledgeArticle::getAuthorId)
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

    /** 单条文章 → 管理端分页 DTO */
    private KnowledgePageResponseDTO toPageDTO(KnowledgeArticle article,
                                               Map<String, String> categoryNameMap,
                                               Map<Long, String> authorNameMap) {
        KnowledgePageResponseDTO dto = new KnowledgePageResponseDTO();
        dto.id = article.getId();
        dto.categoryId = article.getCategoryId();
        dto.categoryName = categoryNameMap.getOrDefault(article.getCategoryId(), "");
        dto.title = article.getTitle();
        dto.summary = article.getSummary();
        dto.authorName = authorNameMap.getOrDefault(article.getAuthorId(), "");
        dto.readCount = article.getReadCount();
        dto.status = article.getStatus();
        dto.statusText = article.getStatus() != null && article.getStatus() == 1 ? "已发布" : "草稿";
        dto.isFavorited = false;
        dto.favoriteCount = 0;
        dto.publishedAt = article.getPublishedAt();
        dto.createdAt = article.getCreatedAt();
        dto.updatedAt = article.getUpdatedAt();
        return dto;
    }

    private static boolean isNotBlank(String s) {
        return s != null && !s.isBlank();
    }

    /**
     * 新增知识文章
     * @param knowledgeCommandDTO
     */
    public void addKnowledgeArticle(KnowledgeCommandDTO knowledgeCommandDTO) {
        KnowledgeArticle knowledgeArticle = new KnowledgeArticle();
        BeanUtil.copyProperties(knowledgeCommandDTO, knowledgeArticle);

        //获得用户ID
        //如何从用户中解析出当前用户的id
        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT decodedJWT = JwtTokenUtil.verifyToken(token);
        Long authorId = decodedJWT.getClaim("userId").asLong();

        knowledgeArticle.setAuthorId(authorId);

        knowledgeArticle.setCreatedAt(LocalDateTime.now());
        knowledgeArticle.setStatus(0);
        knowledgeArticle.setReadCount(0);
        knowledgeArticle.setUpdatedAt(LocalDateTime.now());

        knowledgeArticleMapper.insert(knowledgeArticle);
    }

    /**
     * 更新文章状态
     * 上下架会影响 AI 推荐结果，状态变更后清除 AI 推荐缓存。
     */
    public void updateKnowledgeArticleStatus(String id, Integer status) {
        KnowledgeArticle article = new KnowledgeArticle();
        article.setId(id);
        article.setStatus(status);
        article.setUpdatedAt(LocalDateTime.now());
        int rows = knowledgeArticleMapper.updateById(article);
        if (rows == 0) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR.getCode(), "文章不存在或状态未变化");
        }
        ultimateAiRecommendService.invalidateCache();
        //下架文章后，清除该文章的向量化标记，避免 RAG 检索召回过期内容
        if(status == 0){
            knowledgeBaseService.clearArticleVectors(id);
            int affected = knowledgeBaseService.removeArticleFromAllBases(id);
            log.info("文章 {} 正文已变更，已从 {} 个知识库移除并清除向量，用户重新添加后重建", id, affected);
        }

    }

    /**
     * 更新知识文章。
     * <p>正文变更后，之前向量化的结果是旧内容的。这里采用"<b>连带清除引用</b>"策略：
     * 把该文章从所有用户的知识库中移除并清掉向量，由用户按需重新添加。
     * 好处是"关联表有记录"和"向量库有向量"始终一致，不会出现"看得见却搜不到"的中间态。
     * 见 {@link KnowledgeBaseService#removeArticleFromAllBases(String)}。</p>
     * @param id
     * @param knowledgeCommandDTO
     */
    public void updateKnowledgeArticle(String id, KnowledgeCommandDTO knowledgeCommandDTO) {
        // 先取旧记录：既用于校验存在性，也用于判断正文是否真的变了
        KnowledgeArticle old = knowledgeArticleMapper.selectById(id);
        if (old == null) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR.getCode(), "文章不存在");
        }

        KnowledgeArticle knowledgeArticle = new KnowledgeArticle();
        BeanUtil.copyProperties(knowledgeCommandDTO, knowledgeArticle);
        LambdaUpdateWrapper<KnowledgeArticle> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(KnowledgeArticle::getId, id);
        knowledgeArticle.setUpdatedAt(LocalDateTime.now());
        int rows = knowledgeArticleMapper.update(knowledgeArticle, updateWrapper);
        if (rows == 0) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR.getCode(), "文章不存在或未更新");
        }

        // 只有正文真变了才动引用：标题、分类、标签的改动不影响已向量化的正文，
        // 无差别清除会白白浪费一次向量化 API 调用，也会无谓地打断用户的知识库
        if (contentChanged(old.getContent(), knowledgeCommandDTO.getContent())) {
            int affected = knowledgeBaseService.removeArticleFromAllBases(id);
            log.info("文章 {} 正文已变更，已从 {} 个知识库移除并清除向量，用户重新添加后重建", id, affected);
        }
    }

    /** 判断本次更新是否真的修改了正文（DTO 未传正文时视为不修改） */
    private static boolean contentChanged(String oldContent, String newContent) {
        return newContent != null && !newContent.equals(oldContent);
    }

    /**
     * 删除知识文章。
     * <p>文章本身没了，引用它的知识库就不该再留着它——连带清掉关联记录与向量，
     * 避免出现"知识库里看得见、检索却搜不到"的中间态。用户按需重新添加即可。</p>
     * @param id
     */
    public void deleteKnowledgeArticle(String id) {
        int rows = knowledgeArticleMapper.deleteById(id);
        if (rows == 0) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR.getCode(), "文章不存在或已删除");
        }
        int affected = knowledgeBaseService.removeArticleFromAllBases(id);
        log.info("文章 {} 已删除，已从 {} 个知识库移除并清除向量", id, affected);
    }


}
