package com.quzhijie.server.features.resources.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("tool_resource_icons")
public class ToolResourceIcon {
    @TableId(type = IdType.INPUT)
    private String resourceId;
    private byte[] png;
}
