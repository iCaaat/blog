package com.quzhijie.server.features.blog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PostWriteRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Pattern(regexp = "[a-z0-9]+(?:-[a-z0-9]+)*") @Size(max = 160) String slug,
        @NotBlank @Size(max = 80) String category,
        @NotNull @Size(max = 500) String excerpt,
        @NotNull @Size(max = 1000000) String bodyMarkdown,
        @Size(max = 512) String coverUrl,
        @Size(max = 255) String coverAlt
) {
}
