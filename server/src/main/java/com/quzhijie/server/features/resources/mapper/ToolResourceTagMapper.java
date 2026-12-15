package com.quzhijie.server.features.resources.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ToolResourceTagMapper {
    record Tag(String resourceId, String name) {}

    @Select("""
            <script>
            SELECT resource_id, name FROM tool_resource_tags WHERE resource_id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            ORDER BY resource_id, name
            </script>
            """)
    List<Tag> forResources(@Param("ids") List<String> ids);

    @Delete("DELETE FROM tool_resource_tags WHERE resource_id = #{id}")
    void clear(String id);

    @Insert("""
            <script>
            INSERT INTO tool_resource_tags (resource_id, name) VALUES
            <foreach collection="names" item="name" separator=",">(#{id}, #{name})</foreach>
            </script>
            """)
    void add(@Param("id") String id, @Param("names") List<String> names);
}
