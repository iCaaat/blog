package com.quzhijie.server.features.blog.controller;

import com.quzhijie.server.features.blog.dto.AdminPostPage;
import com.quzhijie.server.features.blog.dto.AdminPostResponse;
import com.quzhijie.server.features.blog.dto.PostWriteRequest;
import com.quzhijie.server.features.blog.service.AdminPostService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/posts")
public class AdminPostController {
    private final AdminPostService posts;

    @GetMapping
    public AdminPostPage list(@RequestParam(defaultValue = "1") int page,
                              @RequestParam(defaultValue = "10") int size,
                              @RequestParam(required = false) String status,
                              @RequestParam(required = false) String category) {
        return posts.list(page, size, status, category);
    }

    @GetMapping("/{id}")
    public AdminPostResponse detail(@PathVariable long id) {
        return AdminPostResponse.from(posts.find(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminPostResponse create(@Valid @RequestBody PostWriteRequest request) {
        return AdminPostResponse.from(posts.create(request));
    }

    @PutMapping("/{id}")
    public AdminPostResponse update(@PathVariable long id, @Valid @RequestBody PostWriteRequest request) {
        return AdminPostResponse.from(posts.update(id, request));
    }

    @PostMapping("/{id}/publish")
    public AdminPostResponse publish(@PathVariable long id) {
        return AdminPostResponse.from(posts.publish(id));
    }

    @PostMapping("/{id}/unpublish")
    public AdminPostResponse unpublish(@PathVariable long id) {
        return AdminPostResponse.from(posts.unpublish(id));
    }
}
