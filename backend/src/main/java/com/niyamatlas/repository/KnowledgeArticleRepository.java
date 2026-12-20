package com.niyamatlas.repository;

import com.niyamatlas.model.KnowledgeArticle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface KnowledgeArticleRepository extends JpaRepository<KnowledgeArticle, Long> {

    List<KnowledgeArticle> findAllByOrderByCreatedAtDesc();

    @Query("select a from KnowledgeArticle a where lower(a.title) like lower(concat('%', :q, '%')) "
            + "or lower(a.content) like lower(concat('%', :q, '%')) "
            + "or lower(a.tags) like lower(concat('%', :q, '%')) "
            + "order by a.createdAt desc")
    List<KnowledgeArticle> search(@Param("q") String q);
}
