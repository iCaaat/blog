package com.quzhijie.server.features.files.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.quzhijie.server.features.files.entity.FileFolder;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface FileFolderMapper extends BaseMapper<FileFolder> {
}
