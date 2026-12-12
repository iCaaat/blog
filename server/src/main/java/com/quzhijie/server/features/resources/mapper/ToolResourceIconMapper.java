package com.quzhijie.server.features.resources.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.quzhijie.server.features.resources.entity.ToolResourceIcon;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ToolResourceIconMapper extends BaseMapper<ToolResourceIcon> {
    @Insert("""
            INSERT INTO tool_resource_icons (resource_id, png) VALUES (#{id}, #{png,jdbcType=BLOB})
            ON DUPLICATE KEY UPDATE png = #{png,jdbcType=BLOB}
            """)
    void save(@Param("id") String id, @Param("png") byte[] png);
}
