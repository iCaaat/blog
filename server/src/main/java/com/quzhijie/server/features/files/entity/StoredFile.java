package com.quzhijie.server.features.files.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("stored_files")
public class StoredFile {
    @TableId(type = IdType.INPUT)
    private String id;
    private String folderId;
    private String originalName;
    private String storageKey;
    private String contentType;
    private long sizeBytes;
    private String sha256;
    private String purpose;
    private String visibility;
    private String state;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
