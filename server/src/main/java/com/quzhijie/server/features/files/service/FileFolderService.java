package com.quzhijie.server.features.files.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.quzhijie.server.features.files.entity.FileFolder;
import com.quzhijie.server.features.files.mapper.FileFolderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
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
        if (id != null) require(id, false);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<FileFolder> path(String id) {
        return ancestors(id, null);
    }

    @Transactional
    public FileFolder rename(String id, String name) {
        folders.update(Wrappers.<FileFolder>lambdaUpdate().eq(FileFolder::getId, id)
                .set(FileFolder::getName, FileName.requireValid(name)));
        return require(id, false);
    }

    @Transactional
    public FileFolder move(String id, String parentId) {
        try {
            FileFolder folder = require(id, true);
            if (Objects.equals(folder.getParentId(), parentId)) return folder;
            // Lock the destination's ancestors so two moves cannot validate against stale parent links.
            ancestors(parentId, id);
            folders.update(Wrappers.<FileFolder>lambdaUpdate().eq(FileFolder::getId, id)
                    .set(FileFolder::getParentId, parentId));
            folder.setParentId(parentId);
            return folder;
        } catch (PessimisticLockingFailureException concurrentMove) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "目录正在被修改，请重试", concurrentMove);
        }
    }

    public void deleteEmpty(String id) {
        try {
            // Both directory and file foreign keys guard against concurrent additions.
            folders.deleteById(id);
        } catch (DataIntegrityViolationException nonEmpty) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "文件夹内还有文件或子文件夹，请先整理后再删除", nonEmpty);
        }
    }

    private List<FileFolder> ancestors(String id, String movingId) {
        var path = new ArrayList<FileFolder>();
        var seen = new HashSet<String>();
        String current = id;
        while (current != null) {
            if (current.equals(movingId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "不能将文件夹移入自身或其子文件夹");
            }
            if (!seen.add(current)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "文件夹路径存在循环");
            }
            FileFolder folder = require(current, movingId != null);
            path.add(folder);
            current = folder.getParentId();
        }
        Collections.reverse(path);
        return path;
    }

    private FileFolder require(String id, boolean lock) {
        FileFolder folder = lock
                ? folders.selectOne(Wrappers.<FileFolder>lambdaQuery().eq(FileFolder::getId, id).last("FOR UPDATE"))
                : folders.selectById(id);
        if (folder == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "文件夹不存在");
        return folder;
    }
}
