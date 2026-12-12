package com.quzhijie.server.features.files.dto;

import com.quzhijie.server.features.files.entity.StoredFile;
import com.quzhijie.server.features.files.service.FileIconService;

import java.time.LocalDateTime;

public record FileItem(
        String id, String folderId, String name, String contentType, long sizeBytes, String sha256,
        String purpose, String visibility, LocalDateTime createdAt, LocalDateTime updatedAt,
        String downloadUrl, String previewUrl, String iconUrl
) {
    public static FileItem from(StoredFile file) {
        String path = ("PUBLIC".equals(file.getVisibility()) ? "/api/files/" : "/api/admin/files/") + file.getId();
        return new FileItem(file.getId(), file.getFolderId(), file.getOriginalName(), file.getContentType(),
                file.getSizeBytes(), file.getSha256(), file.getPurpose(), file.getVisibility(),
                file.getCreatedAt(), file.getUpdatedAt(), path + "/download",
                file.getContentType().startsWith("image/") ? path + "/preview" : null,
                FileIconService.supports(file.getOriginalName()) ? "/api/admin/files/" + file.getId() + "/icon" : null);
    }
}
