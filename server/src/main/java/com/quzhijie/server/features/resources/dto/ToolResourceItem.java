package com.quzhijie.server.features.resources.dto;

import com.quzhijie.server.features.files.entity.StoredFile;
import com.quzhijie.server.features.resources.entity.ToolResource;
import com.quzhijie.server.features.resources.entity.ToolResource.Type;

public record ToolResourceItem(
        String id, String name, Type type, String category, String description, String platforms,
        String websiteUrl, String downloadUrl, String installerFileId
) {
    public static ToolResourceItem from(ToolResource resource, String installerFileId) {
        return new ToolResourceItem(resource.getId(), resource.getName(), resource.getType(),
                resource.getCategory(), resource.getDescription(), resource.getPlatforms(),
                resource.getWebsiteUrl(), resource.getDownloadUrl(), installerFileId);
    }

    public record Installer(String id, String name, String visibility) {
        public static Installer from(StoredFile file) {
            return new Installer(file.getId(), file.getOriginalName(), file.getVisibility());
        }
    }
}
