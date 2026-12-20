package com.niyamatlas.controller;

import com.niyamatlas.dto.ArticleDto;
import com.niyamatlas.dto.ArticleRequest;
import com.niyamatlas.service.KnowledgeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/kb")
public class KnowledgeController {

    private final KnowledgeService service;

    public KnowledgeController(KnowledgeService service) {
        this.service = service;
    }

    @GetMapping
    public List<ArticleDto> list(@RequestParam(name = "q", required = false) String query) {
        return query == null || query.isBlank() ? service.all() : service.search(query);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('AGENT','ADMIN')")
    public ArticleDto create(@Valid @RequestBody ArticleRequest request) {
        return service.create(request);
    }
}
