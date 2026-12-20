package com.niyamatlas.service;

import com.niyamatlas.dto.ArticleDto;
import com.niyamatlas.dto.ArticleRequest;
import com.niyamatlas.model.KnowledgeArticle;
import com.niyamatlas.repository.KnowledgeArticleRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class KnowledgeService {

    private final KnowledgeArticleRepository articles;

    public KnowledgeService(KnowledgeArticleRepository articles) {
        this.articles = articles;
    }

    /** Articles are read far more often than they change, so the full list is cached in Redis. */
    @Cacheable(value = "knowledge", key = "'all'")
    @Transactional(readOnly = true)
    public ArrayList<ArticleDto> all() {
        ArrayList<ArticleDto> result = new ArrayList<>();
        articles.findAllByOrderByCreatedAtDesc().forEach(a -> result.add(ArticleDto.from(a)));
        return result;
    }

    @Transactional(readOnly = true)
    public List<ArticleDto> search(String query) {
        List<ArticleDto> result = new ArrayList<>();
        articles.search(query.trim()).forEach(a -> result.add(ArticleDto.from(a)));
        return result;
    }

    @Transactional
    @CacheEvict(value = "knowledge", allEntries = true)
    public ArticleDto create(ArticleRequest req) {
        String tags = req.tags() == null || req.tags().isBlank() ? null : req.tags().trim();
        KnowledgeArticle saved = articles.save(
                new KnowledgeArticle(req.title().trim(), req.category().trim(), req.content().trim(), tags));
        return ArticleDto.from(saved);
    }
}
