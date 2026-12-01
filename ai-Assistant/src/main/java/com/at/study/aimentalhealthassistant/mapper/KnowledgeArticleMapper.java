package com.at.study.aimentalhealthassistant.mapper;

import com.at.study.aimentalhealthassistant.entity.KnowledgeArticle;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface KnowledgeArticleMapper extends BaseMapper<KnowledgeArticle> {

    /**
     * 按创建时间倒序分页查询已发布文章
     */
    @Select("SELECT * FROM knowledge_article WHERE status = 1 ORDER BY created_at DESC LIMIT #{offset}, #{size}")
    List<KnowledgeArticle> selectPublishedByCreatedAtDesc(@Param("offset") int offset, @Param("size") int size);

    /**
     * 查询全部已发布文章（供 AI 分析推荐，建议加 LIMIT 控制数量）
     */
    @Select("SELECT * FROM knowledge_article WHERE status = 1 ORDER BY read_count DESC LIMIT #{limit}")
    List<KnowledgeArticle> selectPublishedTopByReadCount(@Param("limit") int limit);

    /**
     * 查询已发布文章总数
     */
    @Select("SELECT COUNT(*) FROM knowledge_article WHERE status = 1")
    long countPublished();

    /**
     * 按阅读量降序取 N 篇已发布文章（排除指定的 ID 列表），用于 AI 分批分析
     */
    @Select("<script>" +
            "SELECT * FROM knowledge_article WHERE status = 1 " +
            "<if test='excludeIds != null and excludeIds.size() > 0'>" +
            "AND id NOT IN <foreach collection='excludeIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> " +
            "</if>" +
            "ORDER BY read_count DESC LIMIT #{limit}" +
            "</script>")
    List<KnowledgeArticle> selectTopByReadCountExcluding(@Param("limit") int limit,
                                                          @Param("excludeIds") List<String> excludeIds);

    /**
     * 按创建时间倒序取最新的 N 篇已发布文章（紧急分析用）
     */
    @Select("SELECT * FROM knowledge_article WHERE status = 1 ORDER BY created_at DESC LIMIT #{limit}")
    List<KnowledgeArticle> selectLatest(@Param("limit") int limit);

    /**
     * 查询指定时间之后更新过的已发布文章（增量更新用）
     */
    @Select("SELECT * FROM knowledge_article WHERE status = 1 AND updated_at > #{since} ORDER BY updated_at DESC")
    List<KnowledgeArticle> selectUpdatedAfter(@Param("since") LocalDateTime since);

    /**
     * 查询所有已发布文章的 ID 列表（全量分析用）
     */
    @Select("SELECT id FROM knowledge_article WHERE status = 1")
    List<String> selectAllPublishedIds();

    /**
     * 查询指定分类下的文章数量
     */
    @Select("SELECT COUNT(*) FROM knowledge_article WHERE category_id = #{id}")
    int countByCategoryId(String id);

    /**
     * 更新文章阅读量
     * @param id
     * @param i
     */
    @Update("UPDATE knowledge_article SET read_count = read_count + #{i} WHERE id = #{id}")
    void updateReadCount(String id, int i);
}
