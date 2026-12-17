package com.quzhijie.server.features.diary.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public final class DiaryPasscode {
    private DiaryPasscode() {}

    public record Create(@NotBlank @Size(max = 80) String label,
                         @NotBlank @Size(min = 6, max = 72) String passcode) {}
    public record Unlock(@NotBlank @Size(max = 72) String passcode) {}
    public record Summary(String id, String label, LocalDateTime createdAt) {}
    public record Secret(String id, String hash) {}
}
