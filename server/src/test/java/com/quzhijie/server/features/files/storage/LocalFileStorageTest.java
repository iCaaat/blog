package com.quzhijie.server.features.files.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalFileStorageTest {
    @TempDir Path directory;

    @Test
    void storesBytesAndCalculatesTheirDigest() throws Exception {
        var storage = new LocalFileStorage(directory);
        String key = UUID.randomUUID().toString();
        var result = storage.store(key, new ByteArrayInputStream(new byte[]{97, 98, 99}), 3);
        assertThat(result.size()).isEqualTo(3);
        assertThat(result.sha256()).isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        try (var input = storage.open(key).getInputStream()) {
            assertThat(input.readAllBytes()).containsExactly(97, 98, 99);
        }
        storage.delete(key);
        assertThat(Files.exists(directory.resolve(key))).isFalse();
    }

    @Test
    void oversizedOrInvalidWritesLeaveNoStoredObject() throws Exception {
        var storage = new LocalFileStorage(directory);
        String key = UUID.randomUUID().toString();
        assertThatThrownBy(() -> storage.store(key, new ByteArrayInputStream(new byte[]{1, 2, 3}), 2))
                .isInstanceOf(java.io.IOException.class);
        assertThatThrownBy(() -> storage.open("../outside")).isInstanceOf(IllegalArgumentException.class);
        try (var files = Files.list(directory)) {
            assertThat(files.count()).isZero();
        }
    }
}
