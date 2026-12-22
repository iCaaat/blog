package com.quzhijie.server.features.passcodes.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;

public final class AccessPasscode {
    public static final int DEFAULT_HOURS = 72;
    public static final int MAX_HOURS = 8760;

    private AccessPasscode() {}

    public record Create(@NotBlank @Size(max = 80) String label,
                         @NotBlank @Size(min = 6, max = 72) String passcode,
                         @Min(1) @Max(MAX_HOURS) Integer validityHours) {}
    public record Validity(@NotNull @Min(1) @Max(MAX_HOURS) Integer validityHours) {}
    public record Unlock(@NotBlank @Size(max = 72) String passcode) {}
    public record Summary(String id, String label, int validityHours, LocalDateTime createdAt) {}
    public record Secret(String id, String hash, int validityHours, int sessionVersion) {}
}
