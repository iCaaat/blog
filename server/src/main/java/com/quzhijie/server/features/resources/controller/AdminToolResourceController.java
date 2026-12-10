package com.quzhijie.server.features.resources.controller;

import com.quzhijie.server.features.resources.dto.AdminToolResourceItem;
import com.quzhijie.server.features.resources.dto.ToolResourceWrite;
import com.quzhijie.server.features.resources.service.ToolResourceService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/resources")
public class AdminToolResourceController {
    private final ToolResourceService resources;

    @GetMapping
    public List<AdminToolResourceItem> list() {
        return resources.adminList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminToolResourceItem create(@Valid @RequestBody ToolResourceWrite request) {
        return resources.create(request);
    }

    @PutMapping("/{id}")
    public AdminToolResourceItem update(@PathVariable UUID id, @Valid @RequestBody ToolResourceWrite request) {
        return resources.update(id.toString(), request);
    }

    @PatchMapping("/{id}/visibility")
    public AdminToolResourceItem setVisible(@PathVariable UUID id, @Valid @RequestBody ResourceVisibility request) {
        return resources.setVisible(id.toString(), request.visible());
    }

    public record ResourceVisibility(@NotNull Boolean visible) {
    }
}
