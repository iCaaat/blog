package com.quzhijie.server.features.files.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class FileName {
    private FileName() {
    }

    static String requireValid(String value) {
        String name = value == null ? "" : value.strip();
        if (name.isBlank() || name.length() > 255 || name.equals(".") || name.equals("..")
                || name.indexOf('/') >= 0 || name.indexOf('\\') >= 0 || name.chars().anyMatch(Character::isISOControl)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "文件或文件夹名称无效");
        }
        return name;
    }
}
