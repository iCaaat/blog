package com.quzhijie.server.features.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.quzhijie.server.features.auth.entity.AdminUser;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;

@Mapper
public interface AdminUserMapper extends BaseMapper<AdminUser> {
    default AdminUser findByUsername(String username) {
        return selectOne(Wrappers.<AdminUser>lambdaQuery().eq(AdminUser::getUsername, username));
    }

    default void updateLastLogin(String username, LocalDateTime timestamp) {
        update(Wrappers.<AdminUser>lambdaUpdate()
                .eq(AdminUser::getUsername, username)
                .set(AdminUser::getLastLoginAt, timestamp));
    }
}
