package com.quzhijie.server.features.files.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("file_icons")
public class FileIcon {
    @TableId(type = IdType.INPUT)
    private String fileId;
    private byte[] png;
}
