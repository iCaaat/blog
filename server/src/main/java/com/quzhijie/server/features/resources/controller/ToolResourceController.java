package com.quzhijie.server.features.resources.controller;

import com.quzhijie.server.features.resources.dto.ToolResourceItem;
import com.quzhijie.server.features.resources.service.ToolResourceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class ToolResourceController {
    private final ToolResourceService resources;

    @GetMapping("/api/resources")
    public List<ToolResourceItem> list() {
        return resources.publicList();
    }
}
