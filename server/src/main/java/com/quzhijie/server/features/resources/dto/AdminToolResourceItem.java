package com.quzhijie.server.features.resources.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.quzhijie.server.features.files.entity.StoredFile;
import com.quzhijie.server.features.resources.entity.ToolResource;
import com.quzhijie.server.features.resources.dto.ToolResourceItem.Installer;

import java.util.List;

public record AdminToolResourceItem(
        @JsonUnwrapped ToolResourceItem item, boolean visible, Installer installer, boolean hasCustomIcon
) {
    public static AdminToolResourceItem from(ToolResource resource, StoredFile file, boolean hasCustomIcon, List<String> tags) {
        return new AdminToolResourceItem(ToolResourceItem.from(resource, resource.getInstallerFileId(), null, tags),
                resource.isVisible(), file == null ? null : Installer.from(file), hasCustomIcon);
    }
}
