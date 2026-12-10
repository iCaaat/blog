package com.quzhijie.server.features.files.storage;

import org.springframework.core.io.Resource;

import java.io.IOException;
import java.io.InputStream;

public interface FileStorage {
    StoredObject store(String key, InputStream input, long maxBytes) throws IOException;

    Resource open(String key) throws IOException;

    void delete(String key) throws IOException;

    record StoredObject(long size, String sha256) {
    }

    class SizeLimitExceededException extends IOException {
    }
}
