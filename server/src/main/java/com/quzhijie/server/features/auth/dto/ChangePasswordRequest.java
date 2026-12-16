package com.quzhijie.server.features.auth.dto;

public record ChangePasswordRequest(String currentPassword, String newPassword) {
    @Override
    public String toString() {
        return "ChangePasswordRequest[redacted]";
    }
}
