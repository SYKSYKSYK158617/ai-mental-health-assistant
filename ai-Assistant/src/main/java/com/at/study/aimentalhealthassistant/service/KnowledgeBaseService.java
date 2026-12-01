package com.at.study.aimentalhealthassistant.service;

import com.at.study.aimentalhealthassistant.DTO.command.KnowledgeBaseCommandDTO;
import com.at.study.aimentalhealthassistant.DTO.response.KnowledgeBasePageResponseDTO;
import com.at.study.aimentalhealthassistant.DTO.response.KnowledgePageResponseDTO;
import com.at.study.aimentalhealthassistant.common.PageResult;
import com.at.study.aimentalhealthassistant.common.ResultCode;
import com.at.study.aimentalhealthassistant.entity.KnowledgeArticle;
import com.at.study.aimentalhealthassistant.entity.KnowledgeBase;
import com.at.study.aimentalhealthassistant.entity.KnowledgeBaseArticle;
import com.at.study.aimentalhealthassistant.exception.BusinessException;
import com.at.study.aimentalhealthassistant.mapper.KnowledgeArticleMapper;
import com.at.study.aimentalhealthassistant.mapper.KnowledgeBaseArticleMapper;
import com.at.study.aimentalhealthassistant.mapper.KnowledgeBaseMapper;
import com.at.study.aimentalhealthassistant.util.CustomTextSplitter;
import com.at.study.aimentalhealthassistant.util.JwtTokenUtil;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.reader.TextReader;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.ai.vectorstore.redis.RedisVectorStore;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.ai.document.Document;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class KnowledgeBaseService {
    @Autowired
    private KnowledgeBaseMapper knowledgeBaseMapper;

    @Autowired
    private KnowledgeBaseArticleMapper knowledgeBaseArticleMapper;

    @Autowired
    private KnowledgeArticleMapper knowledgeArticleMapper;

    private final RedisVectorStore redisVectorStore;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    /** Redis 标记 key 前缀：文章已向量化 */
    private static final String VECTORIZED_KEY_PREFIX = "article:vectorized:";

    /**
     * 向量化标记的有效期。
     * <p>标记不能是永久的：一旦向量索引被误删、或 Redis 被清库，标记却还在，这篇文章就会被
     * 永久判定为"已向量化"，再也不会重建，变成检索黑洞。加过期时间后至少能自愈。</p>
     */
    private static final Duration VECTORIZED_KEY_TTL = Duration.ofDays(30);

    /**
     * 把文章 ID 规范成向量库里的形式：去掉连字符。
     * <p>RediSearch 的 TAG 查询语法中连字符是特殊字符（表示否定/范围），而 Spring AI 的过滤器
     * 转换器不做转义，所以写入侧和检索侧都必须使用无连字符的形式，否则查询会静默返回空结果。
     * 抽成方法是为了让这个约束在两侧都显式可见，避免只改了一边。</p>
     */
    private static String normalizeArticleId(String articleId) {
        return articleId == null ? null : articleId.replace("-", "");
    }


    public void addKnowledgeBase(KnowledgeBaseCommandDTO knowledgeBaseCommandDTO) {
        KnowledgeBase knowledgeBase = new KnowledgeBase();
        BeanUtils.copyProperties(knowledgeBaseCommandDTO, knowledgeBase);
        //获得用户Id
        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT decodedJWT = JwtTokenUtil.verifyToken(token);
        Long userId = decodedJWT.getClaim("userId").asLong();

        knowledgeBase.setUserId(userId);
        knowledgeBase.setArticleCount(0);
        knowledgeBase.setCreatedAt(LocalDateTime.now());
        knowledgeBase.setUpdatedAt(LocalDateTime.now());
        knowledgeBaseMapper.insert(knowledgeBase);

    }

    public PageResult<KnowledgeBasePageResponseDTO> page(int page, int size) {
        //获得用户Id
        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT decodedJWT = JwtTokenUtil.verifyToken(token);
        Long userId = decodedJWT.getClaim("userId").asLong();

        LambdaQueryWrapper<KnowledgeBase> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(KnowledgeBase::getUserId, userId);

        //分页查询知识库
        Long total = knowledgeBaseMapper.selectCount(queryWrapper);
        Page<KnowledgeBase> pages = knowledgeBaseMapper.selectPage(new Page<>(page, size), queryWrapper);

        List<KnowledgeBase> knowledgeBasePage = pages.getRecords();

        //将查询结果转换为DTO
        List<KnowledgeBasePageResponseDTO> dtoList = knowledgeBasePage.stream().map(kb -> {
            KnowledgeBasePageResponseDTO dto = new KnowledgeBasePageResponseDTO();
            BeanUtils.copyProperties(kb, dto);
            return dto;
        }).toList();

        return new PageResult<>(dtoList, total, size, page, (int) Math.ceil((double) total / size));
    }

    /**
     * 将知识文章批量添加到知识库（同时将文章内容分块向量化存入Redis）
     * @param baseId 知识库ID
     * @param articleIds 文章ID列表
     */
    public void addKnowledgeArticleToBase(Long baseId, List<String> articleIds) {
        int addedCount = 0;
        for (String id : articleIds) {
            KnowledgeArticle article = knowledgeArticleMapper.selectById(id);
            if (article == null) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR.getCode(), "文章不存在: " + id);
            }

            // 检查是否已添加过（关联表唯一索引也会拦截，这里提前判断给出友好提示）
            LambdaQueryWrapper<KnowledgeBaseArticle> existCheck = new LambdaQueryWrapper<>();
            existCheck.eq(KnowledgeBaseArticle::getBaseId, baseId)
                      .eq(KnowledgeBaseArticle::getArticleId, id);
            if (knowledgeBaseArticleMapper.selectCount(existCheck) > 0) {
                continue; // 已存在，跳过
            }

            // 检查文章是否已在Redis向量库中，没有才分块向量化
            String vectorizedKey = VECTORIZED_KEY_PREFIX + id;
            Boolean alreadyVectorized = stringRedisTemplate.hasKey(vectorizedKey);
            if (Boolean.FALSE.equals(alreadyVectorized)) {
                log.info("文章 {} 尚未向量化，开始分块向量化存入Redis", id);
                // 文章内容分块向量化存入Redis
                String name = article.getId() + "_" + article.getTitle();
                String content = article.getContent();
                // 主键是 ASSIGN_UUID 生成的 32 位无连字符 hex，这里的 replace 对当前数据是空操作；
                // 保留是为了兼容可能存在的带连字符历史数据，并让"写入侧必须去连字符"这个约束显式可见
                String vectorArticleId = normalizeArticleId(id);

                // 先删掉该文章的旧向量再写新的：标记可能因过期、Redis 清库或人工干预而"说谎"
                // （标记没了但向量还在），先删后加保证同一个 articleId 不会在向量库里出现两份，
                // 避免检索时召回重复内容。删除失败不阻断添加，但必须留日志——重复向量是隐蔽的脏数据
                try {
                    redisVectorStore.delete(new FilterExpressionBuilder().eq("articleId", vectorArticleId).build());
                } catch (Exception e) {
                    log.warn("重建文章 {} 的向量前清理旧向量失败，可能出现重复向量", id, e);
                }

                Document doc = new Document(content, Map.of("articleId", vectorArticleId, "Name", name));

                // 文本切分
                CustomTextSplitter splitter = new CustomTextSplitter();// 自定义文本切分器
                List<Document> chunks = splitter.apply(List.of(doc)); // 对文章内容进行切分

                // 分批向量存储（embedding API 限制单次 batch size 不能超过 10）
                int batchSize = 10;
                for (int i = 0; i < chunks.size(); i += batchSize) {
                    int end = Math.min(i + batchSize, chunks.size());  //确保最后一个 batch 不越界
                    List<Document> batch = chunks.subList(i, end);  // 获取当前 batch 的子列表
                    // 每个 chunk 都标注 articleId（无连字符形式），后续 RAG 检索时按 articleId 过滤
                    for (Document chunk : batch) {
                        chunk.getMetadata().put("articleId", vectorArticleId);
                    }
                    redisVectorStore.add(batch);
                }
                // 标记该文章已向量化，其他用户添加同一文章时跳过。
                // 必须带过期时间：永久标记一旦与向量数据失配，就是不可自愈的检索黑洞
                stringRedisTemplate.opsForValue().set(vectorizedKey, "1", VECTORIZED_KEY_TTL);
            }

            // 插入知识库文章关联表
            KnowledgeBaseArticle knowledgeBaseArticle = new KnowledgeBaseArticle();
            knowledgeBaseArticle.setBaseId(baseId);
            knowledgeBaseArticle.setArticleId(id);
            knowledgeBaseArticle.setCreatedAt(LocalDateTime.now());
            knowledgeBaseArticleMapper.insert(knowledgeBaseArticle);
            addedCount++;
        }

        // 更新知识库的 article_count
        if (addedCount > 0) {
            KnowledgeBase knowledgeBase = knowledgeBaseMapper.selectById(baseId);
            if (knowledgeBase != null) {
                knowledgeBase.setArticleCount(knowledgeBase.getArticleCount() + addedCount);
                knowledgeBase.setUpdatedAt(LocalDateTime.now());
                knowledgeBaseMapper.updateById(knowledgeBase);
            }
        }
    }

    /**
     * 删除知识库。
     * <p><b>这里只删 MySQL 的两张表，故意不动 Redis 里的向量数据。</b>同一篇文章可能被多个知识库
     * 引用，向量是全局共享的，随某个知识库的删除就清空向量会连带破坏其它知识库的检索。
     * 向量在"文章"这个维度上清理，见 {@link #clearArticleVectors(String)}。</p>
     * @param baseId
     */
    @Transactional
    public void deleteKnowledgeBase(Long baseId) {
        LambdaQueryWrapper<KnowledgeBaseArticle> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(KnowledgeBaseArticle::getBaseId, baseId);
        //查询知识库文章关联表，获取文章ID
        List<String> articleIds = knowledgeBaseArticleMapper.selectArticleId(baseId.toString());
        // 删除知识库文章关联表
        int delete = knowledgeBaseArticleMapper.delete(queryWrapper);
        if (delete > 0) {
            for (String articleId : articleIds) {
                // 全库剩余引用数：减到 0 才清向量
                LambdaQueryWrapper<KnowledgeBaseArticle> remaining = new LambdaQueryWrapper<>();
                remaining.eq(KnowledgeBaseArticle::getArticleId, articleId);
                if (knowledgeBaseArticleMapper.selectCount(remaining) == 0) {
                    clearArticleVectors(articleId);
                    log.info("文章 {} 已无任何知识库引用，向量与向量化标记一并清除", articleId);
                }
            }
        }

        // 删除知识库本身
        knowledgeBaseMapper.deleteById(baseId);
    }

    /**
     * 清除一篇文章的向量数据与"已向量化"标记（供文章更新 / 删除时调用）。
     * <p>两个动作必须成对执行，缺一不可：</p>
     * <ul>
     *   <li><b>删向量</b>——否则正文改了以后检索仍会召回旧文本，模型拿着过期材料回答；
     *       文章被删除后则留下孤儿向量，检索得到"文章已不存在"的内容。</li>
     *   <li><b>删标记</b>——否则下次添加该文章时会被判定为"已向量化"而跳过，
     *       向量永远停留在旧内容上。</li>
     * </ul>
     * <p>多对多共享下，删向量会影响所有引用该文章的知识库，但这是正确行为——正文变了，
     * 所有知识库本就该拿到新内容。清理后不会立刻重建，待下次有人把该文章加入知识库时重新向量化。</p>
     *
     * @param articleId 文章 ID（带或不带连字符均可，内部统一规范化）
     */
    public void clearArticleVectors(String articleId) {
        if (articleId == null || articleId.isBlank()) {
            return;
        }
        String vectorArticleId = normalizeArticleId(articleId);
        try {
            // 按 metadata 过滤删除该文章的全部 chunk，而不是按文档 ID 逐个删：
            // 一篇文章会被切成多个块，每块有独立的文档 ID，只有 articleId 能圈定全部
            redisVectorStore.delete(new FilterExpressionBuilder().eq("articleId", vectorArticleId).build());
            log.info("已清除文章 {} 的向量数据", articleId);
        } catch (Exception e) {
            // 不因删向量失败而跳过删标记：标记若保留会产生"永久不再重建"的脏数据，
            // 删掉则下次会重新向量化（先删后加，可自愈），所以这里选择继续并上报
            log.error("清除文章 {} 的向量数据失败，标记仍将被删除以便后续重建", articleId, e);
        }
        stringRedisTemplate.delete(VECTORIZED_KEY_PREFIX + articleId);
    }

    /**
     * 把一篇文章从<b>所有</b>用户的知识库中移除（正文被修改、或被删除时调用）。
     *
     * <p>策略是"连带清除引用，让用户按需重新添加"，而不是在后台尝试自动重建。这样
     * <b>"关联表有记录"和"向量库有向量"这两个状态永远绑在一起</b>，不会再出现
     * "知识库里看得见、检索却搜不到"的中间态，也不需要读时重建那套并发控制。</p>
     *
     * <p><b>执行顺序是刻意的：先删 MySQL 关联，最后才清 Redis 向量。</b>
     * Redis 不参与 MySQL 事务，顺序决定了中途失败时留下什么：</p>
     * <ul>
     *   <li>先删关联、后清向量 → 最坏留下<b>孤儿向量</b>（已无人引用），无害，可由定时对账清理</li>
     *   <li>反过来 → 留下"关联在、向量没了"，即静默失联，<b>有害</b>（用户看得见却搜不到）</li>
     * </ul>
     *
     * <p>本方法<b>故意不加 {@code @Transactional}</b>：让每次 MySQL 写入即时提交，
     * 保证在触碰 Redis 之前数据库状态已经落地。若被外层事务包住，会退化成
     * "向量先删、事务后提交"，反而丢掉了上面这个保证。</p>
     *
     * @param articleId 文章 ID
     * @return 受影响的知识库数量（供日志与排查）
     */
    public int removeArticleFromAllBases(String articleId) {
        if (articleId == null || articleId.isBlank()) {
            return 0;
        }

        // 1. 先查出受影响的关联记录
        LambdaQueryWrapper<KnowledgeBaseArticle> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KnowledgeBaseArticle::getArticleId, articleId);
        List<KnowledgeBaseArticle> affected = knowledgeBaseArticleMapper.selectList(wrapper);

        List<Long> affectedBaseIds = affected.stream()
                .map(KnowledgeBaseArticle::getBaseId)
                .distinct()
                .collect(Collectors.toList());

        // 2. 删关联（即时提交）
        if (!affected.isEmpty()) {
            knowledgeBaseArticleMapper.delete(wrapper);
        }

        // 3. 重算受影响知识库的文章数
        affectedBaseIds.forEach(this::recalcArticleCount);

        // 4. 最后清向量与向量化标记——保证走到这一步时，数据库状态已经落地
        clearArticleVectors(articleId);

        log.info("文章 {} 已从 {} 个知识库移除（清理关联 {} 条），向量已清除，用户重新添加后才会重建",
                articleId, affectedBaseIds.size(), affected.size());
        return affectedBaseIds.size();
    }

    /**
     * 按关联表实际条数重算并写回 article_count。
     * <p>article_count 是<b>增量累加</b>的（添加时 +N），删除时不会自动回退；
     * 而用"减去删除条数"的写法在多处并发操作下同样会算错，直接重算最稳。</p>
     */
    private void recalcArticleCount(Long baseId) {
        LambdaQueryWrapper<KnowledgeBaseArticle> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KnowledgeBaseArticle::getBaseId, baseId);
        long count = knowledgeBaseArticleMapper.selectCount(wrapper);

        KnowledgeBase knowledgeBase = knowledgeBaseMapper.selectById(baseId);
        if (knowledgeBase != null) {
            knowledgeBase.setArticleCount(Math.toIntExact(count));
            knowledgeBase.setUpdatedAt(LocalDateTime.now());
            knowledgeBaseMapper.updateById(knowledgeBase);
        }
    }

    /**
     * 获取知识库下的文章列表
     * @param baseId
     * @return
     */
    public List<KnowledgePageResponseDTO> getArticlesByBase(Long baseId) {
        LambdaQueryWrapper<KnowledgeBaseArticle> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(KnowledgeBaseArticle::getBaseId, baseId);
        List<KnowledgeBaseArticle> baseArticles = knowledgeBaseArticleMapper.selectList(queryWrapper);

        List<KnowledgePageResponseDTO> articles = new ArrayList<>();
        for (KnowledgeBaseArticle baseArticle : baseArticles) {
            KnowledgeArticle article = knowledgeArticleMapper.selectById(baseArticle.getArticleId());
            if (article != null) {
                KnowledgePageResponseDTO dto = new KnowledgePageResponseDTO();
                BeanUtils.copyProperties(article, dto);
                articles.add(dto);
            }
        }
        return articles;

    }

    /**
     * 从知识库移除文章。
     *
     * <p>移除后判断这篇文章是否<b>已经没有任何知识库引用</b>：减到 0 时，向量已成孤儿
     * （谁都检索不到，却永远占着存储），这时才清向量与标记。这样既不会误删别人还在用的
     * 向量，也不会留下无人清理的孤儿。</p>
     *
     * <p><b>引用数是从关联表实时算的，没有在 Redis 里维护计数器。</b>计数器是派生状态，
     * 一旦与 MySQL 不同步（key 到期、清库、并发丢更新）就会算错；而这里"算少了"的代价
     * 远大于"算多了"——算多了只是留个孤儿（事后可对账清理），算少了却会把别人还在用的
     * 向量删掉，直接退化成"知识库里看得见、检索却搜不到"。关联表是唯一真相源，现算
     * 既不会错，也没有额外维护成本。</p>
     *
     * <p>与 {@link #removeArticleFromAllBases(String)} 同样<b>故意不加 {@code @Transactional}</b>：
     * 保证 MySQL 写入先落库，最后才动 Redis。否则清向量发生在事务提交之前，
     * 一旦提交失败就会留下"关联还在、向量已没"的坏状态。</p>
     *
     * @param baseId 知识库ID
     * @param articleId 文章ID
     */
    public void removeArticleFromBase(Long baseId, String articleId) {
        LambdaQueryWrapper<KnowledgeBaseArticle> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(KnowledgeBaseArticle::getBaseId, baseId)
                    .eq(KnowledgeBaseArticle::getArticleId, articleId);
        int deleted = knowledgeBaseArticleMapper.delete(queryWrapper);

        if (deleted == 0) {
            return;
        }

        // 重算本知识库的文章数（原来是"减去删除条数"，并发下会算错）
        recalcArticleCount(baseId);

        // 全库剩余引用数：减到 0 才清向量
        LambdaQueryWrapper<KnowledgeBaseArticle> remaining = new LambdaQueryWrapper<>();
        remaining.eq(KnowledgeBaseArticle::getArticleId, articleId);
        if (knowledgeBaseArticleMapper.selectCount(remaining) == 0) {
            clearArticleVectors(articleId);
            log.info("文章 {} 已无任何知识库引用，向量与向量化标记一并清除", articleId);
        }
    }
}
