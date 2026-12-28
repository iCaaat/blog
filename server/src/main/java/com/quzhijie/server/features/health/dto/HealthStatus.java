package com.quzhijie.server.features.health.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class HealthStatus {
    private HealthStatus() {}

    public enum Region {
        FRONT_HEAD, FRONT_LEFT_EYE, FRONT_RIGHT_EYE, FRONT_EYES, FRONT_LEFT_EAR, FRONT_RIGHT_EAR,
        FRONT_EARS, FRONT_NOSE, FRONT_FACE, FRONT_MOUTH, FRONT_ENT, FRONT_THROAT, FRONT_NECK,
        FRONT_LEFT_SHOULDER, FRONT_RIGHT_SHOULDER, FRONT_CHEST, FRONT_STOMACH, FRONT_ABDOMEN,
        FRONT_PELVIS, FRONT_LEFT_ARM, FRONT_RIGHT_ARM, FRONT_LEFT_HAND, FRONT_RIGHT_HAND,
        FRONT_LEFT_LEG, FRONT_RIGHT_LEG, FRONT_LEFT_KNEE, FRONT_RIGHT_KNEE, FRONT_LEFT_FOOT,
        FRONT_RIGHT_FOOT,
        BACK_HEAD, BACK_NECK, BACK_LEFT_SHOULDER, BACK_RIGHT_SHOULDER, BACK_UPPER_BACK,
        BACK_LOWER_BACK, BACK_HIP, BACK_LEFT_ARM, BACK_RIGHT_ARM, BACK_LEFT_LEG,
        BACK_RIGHT_LEG, BACK_LEFT_FOOT, BACK_RIGHT_FOOT,
        GENERAL_WHOLE_BODY
    }

    public record Abnormality(String id, Region region, String title, String description, String duration,
                              LocalDateTime observedAt, LocalDateTime resolvedAt, int revision) {}

    public record AbnormalityDraft(@NotNull Region region,
                                   @NotBlank @Size(max = 100) String title,
                                   @Size(max = 2000) String description,
                                   @Size(max = 60) String duration,
                                   @NotNull LocalDateTime observedAt, LocalDateTime resolvedAt,
                                   @NotNull @Min(0) @Max(Integer.MAX_VALUE - 1) Integer revision) {}

    public record Measurement(String id, LocalDateTime measuredAt, BigDecimal heightCm, BigDecimal weightKg,
                              Integer systolic, Integer diastolic, int revision) {}

    public record MeasurementDraft(@NotNull LocalDateTime measuredAt,
                                   @DecimalMin("0.01") @Digits(integer = 3, fraction = 2) BigDecimal heightCm,
                                   @DecimalMin("0.01") @Digits(integer = 3, fraction = 2) BigDecimal weightKg,
                                   @Min(1) @Max(999) Integer systolic,
                                   @Min(1) @Max(999) Integer diastolic,
                                   @NotNull @Min(0) @Max(Integer.MAX_VALUE - 1) Integer revision) {}

    public record Snapshot(List<Abnormality> abnormalities, List<Measurement> measurements) {}
}
