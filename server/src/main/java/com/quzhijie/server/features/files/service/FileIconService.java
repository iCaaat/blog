package com.quzhijie.server.features.files.service;

import com.quzhijie.server.features.files.entity.StoredFile;
import com.quzhijie.server.features.files.enums.FilePurpose;
import com.quzhijie.server.features.files.mapper.FileIconMapper;
import com.quzhijie.server.features.files.storage.FileStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileIconService {
    private final FileIconMapper icons;
    private final FileStorage storage;

    public static boolean supports(String filename) {
        return filename.toLowerCase(Locale.ROOT).endsWith(".exe");
    }

    public byte[] get(StoredFile file) {
        if (FilePurpose.DIARY_IMAGE.name().equals(file.getPurpose())
                || FilePurpose.isMedicineAttachment(file.getPurpose()) || !supports(file.getOriginalName())) return null;
        try {
            var cached = icons.selectById(file.getId());
            if (cached != null) return cached.getPng();

            byte[] png = PeIconExtractor.extract(storage.open(file.getStorageKey()));
            icons.remember(file.getId(), png);
            return png;
        } catch (IOException | DataAccessException failure) {
            log.warn("读取或缓存文件 {} 的图标失败: {}", file.getId(), failure.getClass().getSimpleName());
            return null;
        }
    }
}
