package com.quzhijie.server.features.files.storage;

import org.springframework.core.io.Resource;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.NoSuchFileException;

/** New diary images live separately; older objects stay readable during migration. */
public class DiaryFileStorage implements FileStorage {
    private final FileStorage diary;
    private final FileStorage legacy;

    public DiaryFileStorage(FileStorage diary, FileStorage legacy) {
        this.diary = diary;
        this.legacy = legacy;
    }

    @Override
    public StoredObject store(String key, InputStream input, long maxBytes) throws IOException {
        return diary.store(key, input, maxBytes);
    }

    @Override
    public Resource open(String key) throws IOException {
        try {
            return diary.open(key);
        } catch (NoSuchFileException missing) {
            return legacy.open(key);
        }
    }

    @Override
    public void delete(String key) throws IOException {
        diary.delete(key);
        legacy.delete(key);
    }
}
