package com.niyamatlas.model;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "knowledge_articles")
public class KnowledgeArticle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 80)
    private String category;

    @Column(nullable = false, length = 4000)
    private String content;

    @Column(length = 300)
    private String tags;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public KnowledgeArticle() {
    }

    public KnowledgeArticle(String title, String category, String content, String tags) {
        this.title = title;
        this.category = category;
        this.content = content;
        this.tags = tags;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getCategory() { return category; }
    public String getContent() { return content; }
    public String getTags() { return tags; }
    public Instant getCreatedAt() { return createdAt; }
}
