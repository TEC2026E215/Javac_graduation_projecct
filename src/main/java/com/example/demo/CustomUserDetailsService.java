package com.example.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private static final Logger log = LoggerFactory.getLogger(CustomUserDetailsService.class);

    private final JdbcTemplate jdbc;

    // JdbcTemplate は Spring が application.properties の接続設定から自動で用意する
    public CustomUserDetailsService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public UserDetails loadUserByUsername(String loginId) throws UsernameNotFoundException {
        String sql = "SELECT login_id, user_password, user_role FROM users WHERE login_id = ?";

        try {
            // 1行ずつ UserDetails に変換する。パスワードの照合は Spring Security が行う
            List<UserDetails> users = jdbc.query(
                    sql,
                    (rs, rowNum) -> User.withUsername(rs.getString("login_id"))
                            .password(rs.getString("user_password"))
                            .roles(rs.getString("user_role")) // STUDENT / TEACHER
                            .build(),
                    loginId);

            if (users.isEmpty()) {
                throw new UsernameNotFoundException("ユーザーが見つかりません: " + loginId);
            }
            return users.get(0);

        } catch (DataAccessException e) {
            // DBの障害は「IDが無い」とは区別してログに残す
            log.error("ユーザー取得中にDBエラーが発生しました。loginId={}", loginId, e);
            throw new InternalAuthenticationServiceException("データベースエラーが発生しました。", e);
        }
    }
}
