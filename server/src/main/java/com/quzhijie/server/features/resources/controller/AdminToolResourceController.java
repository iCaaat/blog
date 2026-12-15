package com.quzhijie.server.features.resources.controller;

import com.quzhijie.server.features.resources.dto.AdminToolResourceItem;
import com.quzhijie.server.features.resources.dto.ToolResourceWrite;
import com.quzhijie.server.features.resources.dto.PublishResources;
import com.quzhijie.server.features.resources.service.ToolResourceService;
import com.quzhijie.server.features.resources.service.WebsiteIconService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/resources")
public class AdminToolResourceController {
    private final ToolResourceService resources;
    private final WebsiteIconService websiteIcons;

    @GetMapping
    public List<AdminToolResourceItem> list() {
        return resources.adminList();
    }

    @GetMapping("/{id}/icon")
    public ResponseEntity<byte[]> icon(@PathVariable UUID id) {
        return ToolResourceController.png(resources.adminIcon(id.toString()));
    }

    @PostMapping("/website-icon")
    public ResponseEntity<byte[]> websiteIcon(@Valid @RequestBody WebsiteIconRequest request) {
        return ToolResourceController.png(websiteIcons.fetch(request.url()));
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

    @PatchMapping("/visibility")
    public VisibilityResult setAllVisible(@Valid @RequestBody ResourceVisibility request) {
        return new VisibilityResult(resources.setAllVisible(request.visible()));
    }

    @PostMapping("/publish")
    public PublishResources.Result publish(@Valid @RequestBody PublishResources request) {
        return resources.publish(request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        resources.delete(id.toString());
    }

    public record ResourceVisibility(@NotNull Boolean visible) {
    }

    public record VisibilityResult(int affected) {
    }

    public record WebsiteIconRequest(@NotBlank @Size(max = 1024) String url) {
    }
}
