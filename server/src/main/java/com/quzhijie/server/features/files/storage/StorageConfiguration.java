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
}
