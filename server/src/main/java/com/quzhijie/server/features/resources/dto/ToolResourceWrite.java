package com.quzhijie.server.features.resources.dto;

import com.quzhijie.server.features.resources.entity.ToolResource.Type;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;
import java.util.List;

public record ToolResourceWrite(
        @NotBlank @Size(max = 120) String name,
        @NotNull Type type,
        @NotBlank @Size(max = 80) String category,
        @NotBlank @Size(max = 500) String description,
        @Size(max = 255) String platforms,
        @Size(max = 80) String version,
        @Size(max = 1024) String websiteUrl,
        @Size(max = 1024) String downloadUrl,
        UUID installerFileId,
        @Size(max = 349528) String iconData,
        List<@NotBlank @Size(max = 80) String> tags
) {
}
