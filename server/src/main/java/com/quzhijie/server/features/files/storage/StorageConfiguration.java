package com.quzhijie.server.features.files.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;

@Configuration(proxyBeanMethods = false)
public class StorageConfiguration {
    @Bean
    FileStorage fileStorage(@Value("${app.storage.root}") String root) {
        return new LocalFileStorage(Path.of(root));
    }
}
