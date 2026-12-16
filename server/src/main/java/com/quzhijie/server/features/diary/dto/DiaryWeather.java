package com.quzhijie.server.features.diary.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record DiaryWeather(
        @NotBlank @Size(max = 120) String city,
        @NotNull @Min(-90) @Max(90) @Digits(integer = 2, fraction = 5) BigDecimal latitude,
        @NotNull @Min(-180) @Max(180) @Digits(integer = 3, fraction = 5) BigDecimal longitude,
        @NotBlank @Size(max = 32) String description,
        @Min(0) @Max(99) Integer weatherCode,
        @NotNull @Min(-100) @Max(70) @Digits(integer = 3, fraction = 1) BigDecimal lowTemp,
        @NotNull @Min(-100) @Max(70) @Digits(integer = 3, fraction = 1) BigDecimal highTemp,
        @NotNull @Pattern(regexp = "forecast|archive|manual") String source,
        @Pattern(regexp = "[0-9a-f]{32}") String version
) {}
