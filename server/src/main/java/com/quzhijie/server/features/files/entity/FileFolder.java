package com.quzhijie.server.features.files.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("file_folders")
public class FileFolder {
    @TableId(type = IdType.INPUT)
    private String id;
    private String parentId;
    private String name;
    private LocalDateTime createdAt;
}
