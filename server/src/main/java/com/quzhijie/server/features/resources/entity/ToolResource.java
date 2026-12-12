package com.quzhijie.server.features.resources.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("tool_resources")
public class ToolResource {
    @TableId(type = IdType.INPUT)
    private String id;
    private String name;
    private Type type;
    private String category;
    private String description;
    private String platforms;
    private String version;
    private String websiteUrl;
    private String downloadUrl;
    private String installerFileId;
    private boolean visible;

    public enum Type { SOFTWARE, WEB }
}
