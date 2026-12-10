package com.quzhijie.server.features.blog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.quzhijie.server.features.blog.entity.Post;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface PostMapper extends BaseMapper<Post> {
    @Select("SELECT DISTINCT category FROM posts WHERE status = 'published' ORDER BY category")
    List<String> selectPublishedCategories();

    @Select("SELECT DISTINCT category FROM posts ORDER BY category")
    List<String> selectCategories();
}
