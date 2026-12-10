package com.quzhijie.server.features.files.dto;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.quzhijie.server.features.files.entity.StoredFile;

import java.util.List;

public record FilePage(List<FileItem> records, long page, long pageSize, long total, long pages) {
    public static FilePage from(IPage<StoredFile> result) {
        return new FilePage(result.getRecords().stream().map(FileItem::from).toList(),
                result.getCurrent(), result.getSize(), result.getTotal(), result.getPages());
    }
}
