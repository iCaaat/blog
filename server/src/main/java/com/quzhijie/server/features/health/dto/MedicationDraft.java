package com.quzhijie.server.features.health.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record MedicationDraft(
        @NotNull LocalDate medicationDate,
        @NotNull LocalTime medicationTime,
        UUID medicineId,
        @Size(max = 120) String dosage,
        @Size(max = 120) String frequency,
        @Size(max = 2000) String notes,
        @NotNull @Min(0) @Max(Integer.MAX_VALUE - 1) Integer revision
) {}
