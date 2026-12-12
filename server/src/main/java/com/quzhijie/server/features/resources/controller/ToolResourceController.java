package com.quzhijie.server.features.resources.controller;

import com.quzhijie.server.features.resources.dto.ToolResourceItem;
import com.quzhijie.server.features.resources.service.ToolResourceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class ToolResourceController {
    private final ToolResourceService resources;

    @GetMapping("/api/resources")
    public List<ToolResourceItem> list() {
        return resources.publicList();
    }

    @GetMapping("/api/resources/{id}/icon")
    public ResponseEntity<byte[]> icon(@PathVariable UUID id) {
        return png(resources.publicIcon(id.toString()));
    }

    static ResponseEntity<byte[]> png(byte[] image) {
        if (image == null) return ResponseEntity.notFound().cacheControl(CacheControl.noStore()).build();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.IMAGE_PNG).body(image);
    }
}
