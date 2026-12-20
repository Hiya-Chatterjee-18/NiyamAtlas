package com.niyamatlas.dto;

import com.niyamatlas.model.KnowledgeArticle;

import java.io.Serializable;
import java.time.Instant;

/** Serializable because the article list is cached in Redis. */
public record ArticleDto(Long id, String title, String category, String content, String tags, Instant createdAt)
        implements Serializable {

    public static ArticleDto from(KnowledgeArticle a) {
        return new ArticleDto(a.getId(), a.getTitle(), a.getCategory(), a.getContent(), a.getTags(), a.getCreatedAt());
    }
}
