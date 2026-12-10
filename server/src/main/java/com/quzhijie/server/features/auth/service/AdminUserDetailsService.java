package com.quzhijie.server.features.auth.service;

import com.quzhijie.server.features.auth.mapper.AdminUserMapper;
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
        return User.withUsername(user.getUsername())
                .password(user.getPasswordHash())
                .authorities(user.getRole())
                .disabled(!Boolean.TRUE.equals(user.getEnabled()))
                .build();
    }
}
