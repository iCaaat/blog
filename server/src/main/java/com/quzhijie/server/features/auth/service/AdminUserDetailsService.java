package com.quzhijie.server.features.auth.service;

import com.quzhijie.server.features.auth.mapper.AdminUserMapper;
import com.quzhijie.server.features.auth.entity.AdminUser;
import org.springframework.security.core.authority.AuthorityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AdminUserDetailsService implements UserDetailsService {
    private final AdminUserMapper users;

    @Override
    public UserDetails loadUserByUsername(String username) {
        var user = users.findByUsername(username);
        if (user == null) {
            throw new UsernameNotFoundException("账号不存在");
        }
        return new Principal(user);
    }

    // Use the version read with the hash checked at login, even during concurrent password changes.
    static final class Principal extends User {
        final int sessionVersion;

        Principal(AdminUser user) {
            super(user.getUsername(), user.getPasswordHash(), Boolean.TRUE.equals(user.getEnabled()),
                    true, true, true, AuthorityUtils.createAuthorityList(user.getRole()));
            sessionVersion = user.getSessionVersion();
        }
    }
}
