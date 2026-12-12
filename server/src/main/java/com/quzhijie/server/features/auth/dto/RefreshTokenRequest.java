package com.quzhijie.server.features.auth.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

public record RefreshTokenRequest(@Size(max = 4096) @Pattern(regexp = "\\S+") String refreshToken) {
}
