package com.at.study.aimentalhealthassistant.service;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.at.study.aimentalhealthassistant.DTO.response.KnowledgeResponseDTO;
import com.at.study.aimentalhealthassistant.common.PageResult;
import com.at.study.aimentalhealthassistant.entity.KnowledgeArticle;
import com.at.study.aimentalhealthassistant.mapper.KnowledgeArticleMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * AI 智能推荐——终极组合策略。
 *
 * <p>四层保障：</p>
 * <ol>
 *   <li><b>用户请求时读缓存</b>（毫秒级）— 绝大多数请求命中</li>
 *   <li><b>缓存未命中 → 紧急分析</b>（只分析最新 40 篇，快速响应，约 20 秒）</li>
 *   <li><b>增量更新</b>（每小时）— 只分析最近变更的文章，合并进缓存</li>
 *   <li><b>定时全量分析</b>（每天凌晨 3 点）— 分析全部文章，刷新整个缓存</li>
 * </ol>
 *
 * <p>缓存数据结构：List&lt;EvalResult&gt;（AI 评估后的合格文章列表，按质量评分降序）</p>
 */
@Service
@Slf4j
public class UltimateAiRecommendService {

    // ============ 缓存常量 ============
    private static final String CACHE_KEY = "knowledge:ai:recommend:suitable-results:v2";
    private static final String CACHE_KEY_LAST_FULL_RUN = "knowledge:ai:recommend:last-full-run";
    private static final String CACHE_KEY_LAST_INCREMENTAL_RUN = "knowledge:ai:recommend:last-incremental-run";
    private static final Duration CACHE_TTL = Duration.ofHours(48);   // 48 小时过期（比定时全量的 24 小时长，作为兜底）

    /**
     * 降级结果的缓存有效期。
     * <p><b>不能和正常结果一样缓存 48 小时。</b>降级结果（全部判为合格 + 阅读量折算评分）不是模型评出来的，
     * 它反映的是"AI 此刻不可用"，而不是"这些文章真的都合格"。AI 挂掉可能只是一次网络抖动或上游限流几秒，
     * 但按 48 小时缓存就把几秒的瞬时故障放大成了两天的错误推荐结果。</p>
     * <p><b>但也不应该完全不缓存</b>——那会让故障期间每个请求都去跑一遍紧急分析、再失败一次，
     * 几十秒的阻塞叠加上百次无效的 AI 调用，正是缓存击穿的形态。所以给 1 分钟的短暂挡板：
     * 故障期间只让第一个请求去试，其余请求直接吃这个降级结果；故障恢复后一分钟内自动回源重试。</p>
     */
    private static final Duration DEGRADED_CACHE_TTL = Duration.ofMinutes(1);

    // ============ 业务常量 ============
    private static final int EMERGENCY_ANALYZE_LIMIT = 40;   // 紧急分析：最新 40 篇
    private static final int BATCH_SIZE = 10;                 // AI 分批评估：每批 10 篇
    private static final int MAX_FULL_ANALYZE = 100;          // 定时全量分析：最多分析前 100 篇（避免一次发太多 AI 请求）

    @Autowired
    private KnowledgeArticleMapper mapper;

    @Autowired
    @Qualifier("open-ai")
    private ChatClient chatClient;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private ObjectMapper objectMapper;

    // ==================== 用户请求入口 ====================

    /**
     * 用户请求 AI 推荐分页。
     * <p>路径：读缓存 → 命中则毫秒级返回；未命中则紧急分析（只分析最新 40 篇）</p>
     */
    public PageResult<KnowledgeResponseDTO> getAiRecommendPage(int pageNum, int pageSize) {
        // 1. 读缓存
        List<EvalResult> cached = null;
        try {
            cached = readCache();
        } catch (Exception e) {
            log.warn("[推荐] Redis 读取异常：{}", rootCause(e));
        }

        if (cached != null && !cached.isEmpty()) {
            log.info("✅ [推荐] 缓存命中（{} 篇合格），跳过 AI", cached.size());
            return buildPage(cached, pageNum, pageSize);
        }

        // 2. 缓存未命中 → 紧急分析
        log.warn("⚠️ [推荐] 缓存未命中，触发紧急快速分析（前 {} 篇）", EMERGENCY_ANALYZE_LIMIT);
        long start = System.currentTimeMillis();
        AnalysisOutcome outcome = emergencyAnalyze(EMERGENCY_ANALYZE_LIMIT);
        long cost = System.currentTimeMillis() - start;

        // 3. 写入缓存：正常结果 48 小时，降级结果只给 1 分钟
        try {
            if (outcome.degraded) {
                writeCache(outcome.results, DEGRADED_CACHE_TTL);
                log.warn("⚠️ [推荐] 本轮为降级结果（非模型评估），仅缓存 {} 分钟供快速重试（耗时 {}ms）",
                        DEGRADED_CACHE_TTL.toMinutes(), cost);
            } else {
                writeCache(outcome.results);
                log.info("💾 [推荐] 紧急分析结果已缓存（耗时 {}ms）", cost);
            }
        } catch (Exception e) {
            log.warn("[推荐] 缓存写入失败：{}", rootCause(e));
        }

        return buildPage(outcome.results, pageNum, pageSize);
    }

    // ==================== 紧急分析 ====================

    /**
     * 紧急分析：只分析最新的 limit 篇文章，快速响应。
     * 适用于缓存完全为空（首次部署 + Redis 重启后）的兜底场景。
     */
    private AnalysisOutcome emergencyAnalyze(int limit) {
        List<KnowledgeArticle> articles = mapper.selectLatest(limit);
        if (articles.isEmpty()) {
            return AnalysisOutcome.normal(new ArrayList<>());
        }
        log.info("[紧急分析] 取到 {} 篇最新文章", articles.size());
        return analyzeBatchAndFilter(articles);
    }

    // ==================== 定时：增量更新（每小时） ====================

    /**
     * 只分析最近 1 小时内更新过的文章，合并进现有缓存。
     * 增量只"增"和"改"，删除文章的场景交给定时全量。
     *
     * <p>关于执行频率：分钟字段写作 {@code *}{@code /100}，而分钟取值范围是 0-59，
     * 超出范围的步长只会命中起始值 0，因此本任务实际是<b>每小时的第 0 分钟</b>执行一次，
     * 而不是"每 10 分钟"。若将来要改成每 10 分钟，应写 {@code "0 *}{@code /10 * * * ?"}，
     * 并同步把下面的 {@code minusHours(1)} 改回 {@code minusMinutes(10)}。</p>
     */
    @Scheduled(cron = "0 */100 * * * ?")
    public void incrementalUpdate() {
        log.info("======= [定时增量更新] 开始 =======");
        try {
            // 1. 找到上次增量运行的时间点
            String lastRunStr = redis.opsForValue().get(CACHE_KEY_LAST_INCREMENTAL_RUN);
            LocalDateTime since = (lastRunStr != null && !lastRunStr.isBlank())
                    ? LocalDateTime.parse(lastRunStr)
                    : LocalDateTime.now().minusHours(1);

            // 2. 读取现有缓存
            List<EvalResult> cached = readCache();
            if (cached == null || cached.isEmpty()) {
                log.info("[增量] 缓存为空，跳过（等定时全量）");
                markIncrementalRun();
                return;
            }

            // 3. 找出最近变更的文章
            List<KnowledgeArticle> changed = mapper.selectUpdatedAfter(since);
            if (changed.isEmpty()) {
                log.info("[增量] 没有最近更新的文章，跳过");
                markIncrementalRun();
                return;
            }
            log.info("[增量] 发现 {} 篇最近变更的文章，重新评估...", changed.size());

            // 4. 重新评估变更的文章
            AnalysisOutcome outcome = analyzeBatchAndFilter(changed);

            // 5. 降级结果不写缓存：缓存里那份是模型评出来的，宁可让这几篇保持旧评分，
            //    也不能用不可信的降级结果去覆盖。同时「故意不推进时间戳」——让它留在这个窗口里，
            //    下一轮增量（一般是 1 小时后）会重新把这几篇捞出来评估，相当于自动重试。
            //    如果这里把时间戳推进了，这批文章的更新就会被永久跳过，只能等凌晨全量兜底。
            if (outcome.degraded) {
                log.warn("[增量] 本轮评估发生降级，跳过缓存写入并保留原时间戳，等待下一轮重试");
                return;
            }
            List<EvalResult> newResults = outcome.results;

            // 6. 合并：先从缓存中移除这批文章的旧评估结果，再加入新的
            Set<String> changedIds = changed.stream().map(KnowledgeArticle::getId).collect(Collectors.toSet());
            List<EvalResult> merged = new ArrayList<>();
            for (EvalResult old : cached) {
                if (!changedIds.contains(old.id)) {
                    merged.add(old);
                }
            }
            merged.addAll(newResults);

            // 7. 重新按评分排序
            merged.sort(Comparator.comparingInt((EvalResult r) -> r.qualityScore).reversed());

            // 8. 写回缓存，并把本次运行时间记为下一轮的窗口起点
            writeCache(merged);
            markIncrementalRun();
            log.info("[增量] 合并完成：原有 {} 篇 + 新增 {} 篇，总计 {} 篇",
                    cached.size(), newResults.size(), merged.size());

        } catch (Exception e) {
            log.error("[增量] 异常：{}", rootCause(e), e);
        }
        log.info("======= [定时增量更新] 结束 =======");
    }

    // ==================== 定时：全量分析（每天凌晨 3 点） ====================

    /**
     * 每天凌晨 3 点全量分析。读取全部已发布文章（最多取前 MAX_FULL_ANALYZE 篇高优先级），
     * 分批走 AI 评估，生成新的合格文章列表并整体覆盖缓存。
     */
    @Scheduled(cron = "0 0 3 * * ?")
    public void fullAnalysis() {
        log.info("============================================");
        log.info("  [定时全量分析] 开始（凌晨 3 点）");
        log.info("============================================");
        long start = System.currentTimeMillis();

        try {
            // 1. 取文章（按阅读量降序取前 MAX_FULL_ANALYZE 篇，优先分析热门文章）
            List<KnowledgeArticle> articles = mapper.selectPublishedTopByReadCount(MAX_FULL_ANALYZE);
            if (articles.isEmpty()) {
                log.warn("[全量] 没有已发布的文章，跳过");
                return;
            }
            log.info("[全量] 共 {} 篇文章待分析，分批大小 {}", articles.size(), BATCH_SIZE);

            // 2. 分批评估
            List<EvalResult> allResults = new ArrayList<>();
            boolean degraded = false;
            for (int i = 0; i < articles.size(); i += BATCH_SIZE) {
                int end = Math.min(i + BATCH_SIZE, articles.size());
                List<KnowledgeArticle> batch = articles.subList(i, end);
                log.info("[全量] 批次 {}-{} / {}", i + 1, end, articles.size());
                AnalysisOutcome outcome = analyzeBatchAndFilter(batch);
                allResults.addAll(outcome.results);
                // 任意一批降级，整轮结果就不可信 —— 只覆盖其中一部分同样会污染缓存
                degraded = degraded || outcome.degraded;
            }

            // 3. 降级结果不覆盖缓存：缓存里那份再旧也是模型评出来的，比"全部合格"可信。
            //    这里直接放弃覆盖、保留旧数据，等明天凌晨再跑一次。
            if (degraded) {
                log.warn("[全量] 本轮存在降级批次，放弃覆盖缓存，保留上一份 AI 评估结果");
                return;
            }

            // 4. 按评分降序排序
            allResults.sort(Comparator.comparingInt((EvalResult r) -> r.qualityScore).reversed());

            // 5. 写入缓存
            writeCache(allResults);
            redis.opsForValue().set(CACHE_KEY_LAST_FULL_RUN, LocalDateTime.now().toString(), Duration.ofDays(30));

            long cost = System.currentTimeMillis() - start;
            log.info("============================================");
            log.info("  [全量] 完成！合格文章 {} 篇，耗时 {}ms", allResults.size(), cost);
            log.info("============================================");

        } catch (Exception e) {
            log.error("[全量] 异常：{}", rootCause(e), e);
        }
    }

    // ==================== AI 评估核心（与 KnowledgeService 共享的逻辑） ====================

    /**
     * 单批文章 → AI 评估 → 筛选出合格的 → 排序返回，并带上"本批是否降级"的标记。
     * <p>降级 = 结果不是模型真正评出来的，而是失败兜底出来的（全部判为合格 + 按阅读量折算评分）。
     * 调用方必须据此决定能不能写缓存 —— 这类结果反映的是"AI 此刻不可用"，不是"这些文章真的都合格"。</p>
     */
    private AnalysisOutcome analyzeBatchAndFilter(List<KnowledgeArticle> articles) {
        // 构建 JSON
        JSONArray articleArray = new JSONArray();
        for (KnowledgeArticle a : articles) {
            JSONObject obj = new JSONObject();
            obj.set("id", a.getId());
            obj.set("title", a.getTitle());
            obj.set("summary", a.getSummary());
            String preview = a.getContent() != null && a.getContent().length() > 300
                    ? a.getContent().substring(0, 300) + "..." : a.getContent();
            obj.set("contentPreview", preview);
            obj.set("readCount", a.getReadCount());
            articleArray.add(obj);
        }

        String prompt = buildPrompt(articleArray.toString());
        log.info("    >> AI 评估请求（{} 篇）", articles.size());

        List<EvalResult> results;
        boolean degraded;
        try {
            String aiResponse = chatClient.prompt().user(prompt).call().content();
            ParseOutcome parsed = parseAiResponse(aiResponse, articles);
            results = parsed.results;
            degraded = parsed.degraded;
        } catch (Exception e) {
            // AI 不可用：回退为全部合格，按阅读量评分。这是明确的降级 —— 结果不是模型判的
            log.warn("    !! AI 评估失败，回退为按阅读量排序：{}", rootCause(e));
            results = articles.stream().map(a ->
                    new EvalResult(a.getId(), true,
                            a.getReadCount() != null ? Math.min(a.getReadCount() / 100, 10) : 5,
                            "AI 不可用，按阅读量回退")
            ).collect(Collectors.toList());
            degraded = true;
        }

        // 只保留合格的
        List<EvalResult> suitable = results.stream().filter(r -> r.suitable).collect(Collectors.toList());
        return new AnalysisOutcome(suitable, degraded);
    }

    private String buildPrompt(String articlesJson) {
        return """
                你是一位严格的心理健康内容审核专家。下面是一批文章数据（JSON 数组），每条包含 id、title、summary、contentPreview、readCount。

                请逐篇评估每篇文章是否"适合推荐给用户"，标准如下：
                1. 标题是否清晰准确（模糊、标题党 → 不合适）
                2. 摘要是否简明扼要（过于简略或与正文不符 → 不合适）
                3. 内容是否逻辑合理、专业正确（有事实错误、逻辑混乱 → 不合适）
                4. 内容是否与心理健康领域相关（不相关 → 不合适）

                对每篇文章返回：
                - suitable: true/false（是否适合推荐）
                - qualityScore: 1-10 分（内容质量综合评分，不适合的文章也请打分）
                - reason: 简短理由（10字以内）

                请严格按以下 JSON 格式返回，不要包含其他文字：
                {"results":[{"id":"xxx","suitable":true,"qualityScore":8,"reason":"内容专业逻辑清晰"},{"id":"yyy","suitable":false,"qualityScore":3,"reason":"标题与实际内容不符"}]}

                ===== 文章数据 =====
                %s
                """.formatted(articlesJson);
    }

    /**
     * 解析模型的评估响应。
     * <p>返回里带 {@code degraded} 标记：凡是走到"全部默认通过"兜底的路径，结果都不是模型判的，
     * 一律标记为降级 —— 因为"全部合格"这个结论会直接决定推荐列表的内容，不能当作真实评估结果缓存。</p>
     */
    private ParseOutcome parseAiResponse(String aiResponse, List<KnowledgeArticle> articles) {
        if (aiResponse == null || aiResponse.isBlank()) {
            return new ParseOutcome(defaultAllSuitable(articles), true);
        }
        String json = aiResponse.trim();
        // 去掉 ```json ... ``` 包裹
        if (json.contains("```json")) json = json.substring(json.indexOf("```json") + 7);
        if (json.contains("```")) json = json.substring(0, json.indexOf("```"));
        int start = json.indexOf('{');
        int end = json.lastIndexOf('}');
        if (start == -1 || end == -1) return new ParseOutcome(defaultAllSuitable(articles), true);
        json = json.substring(start, end + 1);

        try {
            JSONObject root = JSONUtil.parseObj(json);
            JSONArray arr = root.getJSONArray("results");
            if (arr == null || arr.isEmpty()) return new ParseOutcome(defaultAllSuitable(articles), true);

            Map<String, EvalResult> map = new HashMap<>();
            for (int i = 0; i < arr.size(); i++) {
                JSONObject item = arr.getJSONObject(i);
                String id = item.getStr("id");
                boolean suitable = item.getBool("suitable", true);
                int score = Math.max(1, Math.min(10, item.getInt("qualityScore", 5)));
                String reason = item.getStr("reason", "");
                map.put(id, new EvalResult(id, suitable, score, reason));
            }

            List<EvalResult> ordered = new ArrayList<>();
            int missing = 0;
            for (KnowledgeArticle a : articles) {
                EvalResult r = map.get(a.getId());
                if (r == null) {
                    // 模型漏评个别文章：这部分仍按"默认通过"处理，但不算整批降级 ——
                    // 其余文章是模型真评的，因为一两篇漏评就整批不缓存，会让缓存反复被击穿。
                    missing++;
                }
                ordered.add(r != null ? r : new EvalResult(a.getId(), true, 5, "AI 未评估，默认通过"));
            }
            if (missing > 0) {
                log.warn("    !! 模型漏评 {} / {} 篇，漏评部分按默认通过处理", missing, articles.size());
            }
            return new ParseOutcome(ordered, false);
        } catch (Exception e) {
            log.warn("    !! AI 响应解析失败：{}", rootCause(e));
            return new ParseOutcome(defaultAllSuitable(articles), true);
        }
    }

    private List<EvalResult> defaultAllSuitable(List<KnowledgeArticle> articles) {
        return articles.stream()
                .map(a -> new EvalResult(a.getId(), true, 5, "解析失败，默认通过"))
                .collect(Collectors.toList());
    }

    // ==================== Redis 缓存读写 ====================

    private List<EvalResult> readCache() {
        String json = redis.opsForValue().get(CACHE_KEY);
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(json, new TypeReference<List<EvalResult>>() {});
        } catch (Exception e) {
            log.warn("[推荐] 缓存反序列化失败：{}", rootCause(e));
            return null;
        }
    }

    /** 正常结果：缓存 48 小时 */
    private void writeCache(List<EvalResult> results) {
        writeCache(results, CACHE_TTL);
    }

    /** 指定有效期的缓存写入：降级结果走短 TTL，避免把瞬时故障固化成长期错误 */
    private void writeCache(List<EvalResult> results, Duration ttl) {
        String json;
        try {
            json = objectMapper.writeValueAsString(results);
        } catch (Exception e) {
            throw new RuntimeException("Jackson 序列化缓存失败", e);
        }
        redis.opsForValue().set(CACHE_KEY, json, ttl);
    }

    /**
     * 记录本轮增量运行时间，作为下一轮的时间窗口起点。
     * <p>只在"这一轮确实处理完了"之后调用。降级的那条路径<b>故意不调用</b>，
     * 让时间戳停在原地，好让下一轮把同一批文章重新捞出来评估 —— 相当于自动重试。</p>
     */
    private void markIncrementalRun() {
        redis.opsForValue().set(CACHE_KEY_LAST_INCREMENTAL_RUN, LocalDateTime.now().toString(), CACHE_TTL);
    }

    /** 外部（如文章 CRUD 入口）调用：手动清除缓存。 */
    public void invalidateCache() {
        try {
            redis.delete(CACHE_KEY);
            log.info("🗑️ [推荐] 缓存已手动清除");
        } catch (Exception e) {
            log.warn("[推荐] 缓存清除失败：{}", rootCause(e));
        }
    }

    // ==================== 分页构建 ====================

    /** 从 EvalResult 列表（只有 id + 评分）构建完整分页 DTO —— DB 查文章详情。 */
    private PageResult<KnowledgeResponseDTO> buildPage(List<EvalResult> suitableResults,
                                                        int pageNum, int pageSize) {
        // 1. DB 查文章详情
        List<String> ids = suitableResults.stream().map(EvalResult::getId).collect(Collectors.toList());
        Map<String, KnowledgeArticle> articleMap = new HashMap<>();
        if (!ids.isEmpty()) {
            mapper.selectBatchIds(ids).forEach(a -> articleMap.put(a.getId(), a));
        }

        // 2. 分页切片
        int from = (pageNum - 1) * pageSize;
        int to = Math.min(from + pageSize, suitableResults.size());

        List<KnowledgeResponseDTO> dtoList = new ArrayList<>();
        if (from < suitableResults.size()) {
            for (int i = from; i < to; i++) {
                KnowledgeArticle a = articleMap.get(suitableResults.get(i).getId());
                if (a != null) dtoList.add(toDTO(a));
            }
        }

        long total = suitableResults.size();
        int pages = (int) Math.ceil((double) total / pageSize);

        log.info("[推荐] 分页返回：第 {} 页 / 共 {} 页 / 本页 {} 条 / 合格文章总数 {}",
                pageNum, pages, dtoList.size(), total);
        return new PageResult<>(dtoList, total, pageSize, pageNum, pages);
    }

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
        if (article.getStatus() != null) dto.setStatusText(article.getStatus() == 1 ? "已发布" : "草稿");
        if (article.getPublishedAt() != null) dto.setPublishedAt(article.getPublishedAt().toString());
        if (article.getCreatedAt() != null) dto.setCreatedAt(article.getCreatedAt().toString());
        if (article.getUpdatedAt() != null) dto.setUpdatedAt(article.getUpdatedAt().toString());
        return dto;
    }

    // ==================== 工具 ====================

    private static String rootCause(Throwable t) {
        Throwable c = t;
        while (c.getCause() != null) c = c.getCause();
        return c.getClass().getSimpleName() + ": " + c.getMessage();
    }

    // ==================== 分析结果容器（内部传递，不进缓存） ====================

    /**
     * 一批文章的分析结果 + "是否降级"标记。
     * <p>降级意味着这份结果<b>不是模型评出来的</b>，而是失败兜底出来的
     * （全部判为合格 + 按阅读量折算评分）。它的语义是"AI 此刻不可用"，
     * 而不是"这些文章真的都合格" —— 调用方必须据此决定写不写缓存、写多久。</p>
     */
    public static class AnalysisOutcome {
        public final List<EvalResult> results;
        public final boolean degraded;

        public AnalysisOutcome(List<EvalResult> results, boolean degraded) {
            this.results = results;
            this.degraded = degraded;
        }

        /** 正常的、模型真正评估过的结果 */
        public static AnalysisOutcome normal(List<EvalResult> results) {
            return new AnalysisOutcome(results, false);
        }
    }

    /** 解析模型响应的结果 + 是否走了降级兜底 */
    private static class ParseOutcome {
        final List<EvalResult> results;
        final boolean degraded;

        ParseOutcome(List<EvalResult> results, boolean degraded) {
            this.results = results;
            this.degraded = degraded;
        }
    }

    // ==================== EvalResult 数据结构（可序列化） ====================

    public static class EvalResult {
        public String id;
        public boolean suitable;
        public int qualityScore;
        public String reason;

        public EvalResult() {}

        public EvalResult(String id, boolean suitable, int qualityScore, String reason) {
            this.id = id;
            this.suitable = suitable;
            this.qualityScore = qualityScore;
            this.reason = reason;
        }

        // Jackson / Lombok 风格 getter（同时支持字段访问和方法访问）
        public String getId() { return id; }
        public boolean isSuitable() { return suitable; }
        public int getQualityScore() { return qualityScore; }
        public String getReason() { return reason; }

        // Lombok 风格 setter（Jackson 反序列化需要）
        public void setId(String id) { this.id = id; }
        public void setSuitable(boolean suitable) { this.suitable = suitable; }
        public void setQualityScore(int qualityScore) { this.qualityScore = qualityScore; }
        public void setReason(String reason) { this.reason = reason; }
    }
}
