package com.example.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

// ※暫定の会員登録API。教員専用の登録APIに置き換える予定
@RestController
public class SignupController {

    private static final Logger log = LoggerFactory.getLogger(SignupController.class);

    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbc;

    public SignupController(PasswordEncoder passwordEncoder, JdbcTemplate jdbc) {
        this.passwordEncoder = passwordEncoder;
        this.jdbc = jdbc;
    }

    @PostMapping("/api/signup")
    public Map<String, Object> signup(
            @RequestParam("username") String username,
            @RequestParam("password") String password,
            @RequestParam("name") String name) {

        Map<String, Object> response = new HashMap<>();

        // 画面から送られてきた生のパスワードをBCryptでハッシュ化する
        String hashedPassword = passwordEncoder.encode(password);

        String sql = "INSERT INTO users (login_id, user_password, user_name, user_role) VALUES (?, ?, ?, ?)";

        try {
            int rowsInserted = jdbc.update(sql, username, hashedPassword, name, "STUDENT");

            if (rowsInserted > 0) {
                response.put("success", true);
                response.put("message", "会員登録が完了しました！");
            } else {
                response.put("success", false);
                response.put("message", "登録に失敗しました。");
            }

        } catch (DuplicateKeyException e) {
            // login_id のUNIQUE制約違反(すでに使われているID)
            response.put("success", false);
            response.put("message", "このIDは既に登録されています。");

        } catch (DataAccessException e) {
            log.error("会員登録中にDBエラーが発生しました。", e);
            response.put("success", false);
            response.put("message", "データベースエラーが発生しました。");
        }

        return response;
    }
}
