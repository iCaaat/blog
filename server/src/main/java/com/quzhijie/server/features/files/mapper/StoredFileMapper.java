package com.quzhijie.server.features.files.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.quzhijie.server.features.files.entity.StoredFile;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface StoredFileMapper extends BaseMapper<StoredFile> {
}
