package com.quzhijie.server.features.auth.dto;

public record TokenResponse(String accessToken, String refreshToken, String username, String role) { }
