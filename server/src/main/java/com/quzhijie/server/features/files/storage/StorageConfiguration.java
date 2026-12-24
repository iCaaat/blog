package com.quzhijie.server.features.files.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.beans.factory.annotation.Qualifier;

import java.nio.file.Path;

@Configuration(proxyBeanMethods = false)
public class StorageConfiguration {
    @Bean
    @Primary
    FileStorage fileStorage(@Value("${app.storage.root}") String root) {
        return new LocalFileStorage(Path.of(root));
    }

    @Bean
    FileStorage diaryFileStorage(@Value("${app.storage.diary-root:./data/diary-images}") String diaryRoot,
                                 @Value("${app.storage.root}") String root,
                                 @Qualifier("fileStorage") FileStorage legacy) {
        Path diary = Path.of(diaryRoot).toAbsolutePath().normalize();
        Path general = Path.of(root).toAbsolutePath().normalize();
        if (diary.startsWith(general) || general.startsWith(diary)) {
            throw new IllegalArgumentException("日记图片与普通文件需要使用独立的存储目录");
        }
        return new DiaryFileStorage(new LocalFileStorage(diary), legacy);
    }

    @Bean
    FileStorage healthFileStorage(@Value("${app.storage.health-root:./data/health-medicines}") String healthRoot,
                                  @Value("${app.storage.diary-root:./data/diary-images}") String diaryRoot,
                                  @Value("${app.storage.root}") String root) {
        Path health = Path.of(healthRoot).toAbsolutePath().normalize();
        for (String otherRoot : new String[]{root, diaryRoot}) {
            Path other = Path.of(otherRoot).toAbsolutePath().normalize();
            if (health.startsWith(other) || other.startsWith(health)) {
                throw new IllegalArgumentException("药品附件需要独立的存储目录");
            }
        }
        return new LocalFileStorage(health);
    }
}
