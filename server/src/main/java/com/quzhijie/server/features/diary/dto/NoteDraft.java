package com.quzhijie.server.features.diary.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalTime;

public record NoteDraft(
        @NotBlank @Size(max = 50000) String body,
        @NotNull @Min(0) Integer revision,
        @NotNull Boolean publish,
        @Size(max = 120) String title,
        @Min(0) Integer titleRevision,
        @Valid DiaryWeather weather,
        LocalTime time
) {}
