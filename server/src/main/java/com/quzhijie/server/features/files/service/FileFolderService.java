package com.quzhijie.server.features.files.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.quzhijie.server.features.files.entity.FileFolder;
import com.quzhijie.server.features.files.mapper.FileFolderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FileFolderService {
    private final FileFolderMapper folders;

    public List<FileFolder> children(String parentId) {
        requireFolder(parentId);
        return folders.selectList(Wrappers.<FileFolder>lambdaQuery()
                .isNull(parentId == null, FileFolder::getParentId)
                .eq(parentId != null, FileFolder::getParentId, parentId)
                .orderByAsc(FileFolder::getName, FileFolder::getId));
    }

    public FileFolder create(String parentId, String name) {
        requireFolder(parentId);
        var folder = new FileFolder();
        folder.setId(UUID.randomUUID().toString());
        folder.setParentId(parentId);
        folder.setName(FileName.requireValid(name));
        folders.insert(folder);
        return folders.selectById(folder.getId());
    }

    public void requireFolder(String id) {
        if (id != null && folders.selectById(id) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "文件夹不存在");
        }
    }
}
