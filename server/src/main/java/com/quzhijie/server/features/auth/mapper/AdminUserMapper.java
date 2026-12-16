package com.quzhijie.server.features.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.quzhijie.server.features.auth.entity.AdminUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface AdminUserMapper extends BaseMapper<AdminUser> {
    @Select("SELECT session_version FROM admin_users WHERE username = #{username} AND enabled = TRUE AND role = #{role}")
    Integer activeVersion(String username, String role);

    @Update("""
            UPDATE admin_users SET password_hash = #{hash}, session_version = session_version + 1
            WHERE id = #{id} AND session_version = #{version} AND enabled = TRUE AND role = 'ROLE_ADMIN'
            """)
    int changePassword(long id, int version, String hash);

    default AdminUser findByUsername(String username) {
        return selectOne(Wrappers.<AdminUser>lambdaQuery().eq(AdminUser::getUsername, username));
    }

    default void updateLastLogin(String username, LocalDateTime timestamp) {
        update(Wrappers.<AdminUser>lambdaUpdate()
                .eq(AdminUser::getUsername, username)
                .set(AdminUser::getLastLoginAt, timestamp));
    }
}
