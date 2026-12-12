package com.quzhijie.server.features.files.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.quzhijie.server.features.files.entity.FileIcon;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface FileIconMapper extends BaseMapper<FileIcon> {
    @Insert("""
            INSERT INTO file_icons (file_id, png) VALUES (#{id}, #{png,jdbcType=BLOB})
            ON DUPLICATE KEY UPDATE file_id = file_id
            """)
    void remember(@Param("id") String id, @Param("png") byte[] png);
}
