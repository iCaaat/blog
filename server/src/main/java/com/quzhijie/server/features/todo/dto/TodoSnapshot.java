package com.quzhijie.server.features.todo.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;

public final class TodoSnapshot {
    private TodoSnapshot() {}

    public record TaskPlacement(String level1, String level2, String level3) {}

    public record TaskGroup(String id, String name, String color, Boolean collapsed) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record TaskItem(
            String id,
            String text,
            Boolean done,
            Boolean collapsed,
            String groupId,
            List<TaskItem> children,
            String reminder,
            String reminderAt,
            String repeat,
            String childListStyle,
            String repeatSeries,
            String repeatAnchor,
            Integer repeatIndex,
            Boolean repeatArchived
    ) {}

    public record TodoData(List<TaskItem> tasks, List<TaskGroup> groups, TaskPlacement taskPlacement) {}

    public record Response(String workspaceId, int schemaVersion, long version, Instant updatedAt, TodoData data) {}

    public record SaveRequest(
            @NotNull Integer schemaVersion,
            @NotNull @Min(0) Long baseVersion,
            @NotNull TodoData data
    ) {}

    // Protocol v1 envelope for desktop Todo.exe (keeps data: null when revision == 0).
    public record ProtocolResponse(
            int schemaVersion,
            String serverId,
            String userId,
            long revision,
            Instant updatedAt,
            TodoData data
    ) {}

    public record ProtocolWriteRequest(
            @NotNull Integer schemaVersion,
            @NotBlank String serverId,
            @NotNull @Min(0) Long baseRevision,
            @NotNull TodoData data
    ) {}

    public record SyncStatus(
            String userId,
            String serverId,
            boolean tokenConfigured,
            boolean enabled,
            long version,
            Instant updatedAt,
            int historyCount
    ) {}

    public record RotatedToken(
            String userId,
            String serverId,
            String token,
            long version
    ) {}
}
