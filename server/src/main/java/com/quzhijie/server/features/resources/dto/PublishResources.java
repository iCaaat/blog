package com.quzhijie.server.features.resources.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

public record PublishResources(@NotEmpty List<@NotNull @Valid Target> items) {
    public record Target(@NotNull UUID id, UUID installerFileId) {}
    public record Result(int entriesShown, int filesPublished) {}
}
