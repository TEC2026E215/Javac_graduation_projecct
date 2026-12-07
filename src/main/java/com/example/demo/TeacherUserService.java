package com.example.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 教員が行うユーザー管理(一覧・登録・削除・パスワードの再発行)。
 * 初期パスワードは自動で作り、登録した直後の1回だけ画面に返す(DBにはハッシュしか残らない)。
 */
@Service
public class TeacherUserService {

    /** 登録する1人分の入力。学生は graduationYear が必要、教員は不要 */
    public record NewUser(String loginId, String name, Integer graduationYear) {
    }

    /** 入力内容に問題がある(画面に message をそのまま表示する) */
    public static class InvalidRequestException extends RuntimeException {
        public InvalidRequestException(String message) {
            super(message);
        }
    }

    /** 対象のユーザーが見つからない */
    public static class UserNotFoundException extends RuntimeException {
        public UserNotFoundException(String message) {
            super(message);
        }
    }

    private static final Logger log = LoggerFactory.getLogger(TeacherUserService.class);
    private static final int PASSWORD_LENGTH = 12;
    private static final int MAX_DELETE = 500;

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;

    public TeacherUserService(JdbcTemplate jdbc, PasswordEncoder passwordEncoder) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
    }

    // ------------------------------------------------------------
    // 一覧(種別・キーワード・卒業予定年で絞り込める)。パスワードは返さない
    // ------------------------------------------------------------
    public List<Map<String, Object>> list(String role, String keyword, Integer graduatedBy) {
        StringBuilder sql = new StringBuilder(
                "SELECT user_id, login_id, user_name, user_role, graduation_year FROM users WHERE 1 = 1");
        List<Object> args = new ArrayList<>();

        if (role != null && UserRules.ROLES.contains(role)) {
            sql.append(" AND user_role = ?");
            args.add(role);
        }
        if (keyword != null && !keyword.isBlank()) {
            String like = "%" + UserRules.escapeLike(keyword.trim()) + "%";
            sql.append(" AND (login_id LIKE ? OR user_name LIKE ?)");
            args.add(like);
            args.add(like);
        }
        if (graduatedBy != null) {
            // 「卒業予定年が ○年 以前」の学生(卒業生の一括削除で使う)
            sql.append(" AND graduation_year IS NOT NULL AND graduation_year <= ?");
            args.add(graduatedBy);
        }
        sql.append(" ORDER BY user_role, graduation_year, login_id");

        return jdbc.query(sql.toString(), (rs, rowNum) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", rs.getLong("user_id"));
            m.put("loginId", rs.getString("login_id"));
            m.put("name", rs.getString("user_name"));
            m.put("role", rs.getString("user_role"));
            int year = rs.getInt("graduation_year");
            m.put("graduationYear", rs.wasNull() ? null : year);
            return m;
        }, args.toArray());
    }

    // ------------------------------------------------------------
    // 登録(1人でも複数でも同じ。1人ずつ結果を返す)
    // ------------------------------------------------------------
    public List<Map<String, Object>> register(String role, List<NewUser> users) {
        if (role == null || !UserRules.ROLES.contains(role)) {
            throw new InvalidRequestException("種別(学生・教員)を選んでください。");
        }
        if (users == null || users.isEmpty()) {
            throw new InvalidRequestException("登録するユーザーがありません。");
        }
        if (users.size() > UserRules.MAX_ROWS) {
            throw new InvalidRequestException("一度に登録できるのは" + UserRules.MAX_ROWS + "人までです。");
        }

        List<Map<String, Object>> results = new ArrayList<>();
        Set<String> seen = new HashSet<>();   // 入力の中で、同じIDが2回出ていないか(大文字小文字は区別しない)

        for (NewUser user : users) {
            String loginId = user == null || user.loginId() == null ? null : user.loginId().trim();
            String name = user == null || user.name() == null ? null : user.name().trim();
            Integer year = user == null ? null : user.graduationYear();

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("loginId", loginId == null ? "" : loginId);
            result.put("name", name == null ? "" : name);

            String problem = UserRules.validate(role, loginId, name, year);
            if (problem == null && !seen.add(loginId.toLowerCase(Locale.ROOT))) {
                problem = "入力の中で、同じIDが重複しています。";
            }
            if (problem != null) {
                result.put("status", "error");
                result.put("message", problem);
                results.add(result);
                continue;
            }

            String password = PasswordGenerator.generate(PASSWORD_LENGTH);
            try {
                jdbc.update(
                        "INSERT INTO users (login_id, user_password, user_name, user_role, graduation_year) "
                                + "VALUES (?, ?, ?, ?, ?)",
                        loginId, passwordEncoder.encode(password), name, role, year);
                result.put("status", "created");
                result.put("password", password);   // この1回だけ。DBにはハッシュしか残らない
            } catch (DuplicateKeyException e) {
                result.put("status", "skipped");
                result.put("message", "このIDは既に登録されています。");
            } catch (DataAccessException e) {
                log.error("ユーザー登録中にDBエラーが発生しました。loginId={}", loginId, e);
                result.put("status", "error");
                result.put("message", "データベースエラーが発生しました。");
            }
            results.add(result);
        }
        return results;
    }

    // ------------------------------------------------------------
    // 削除(複数まとめて)。自分自身は削除できない
    // ------------------------------------------------------------
    public Map<String, Object> delete(List<Long> ids, String actorLoginId) {
        if (ids == null || ids.isEmpty()) {
            throw new InvalidRequestException("削除するユーザーを選んでください。");
        }
        if (ids.size() > MAX_DELETE) {
            throw new InvalidRequestException("一度に削除できるのは" + MAX_DELETE + "人までです。");
        }

        int deleted = 0;
        List<Map<String, Object>> skipped = new ArrayList<>();
        Set<Long> done = new HashSet<>();

        for (Long id : ids) {
            if (id == null || !done.add(id)) {
                continue;
            }
            List<String> loginIds = jdbc.query(
                    "SELECT login_id FROM users WHERE user_id = ?", (rs, rowNum) -> rs.getString("login_id"), id);

            String reason = null;
            String loginId = loginIds.isEmpty() ? null : loginIds.get(0);
            if (loginId == null) {
                reason = "見つかりません(すでに削除されています)。";
            } else if (loginId.equalsIgnoreCase(actorLoginId)) {
                // 自分を消すと、ログインできる教員がいなくなる恐れがある
                reason = "自分自身は削除できません。";
            }

            if (reason != null) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", id);
                m.put("loginId", loginId);
                m.put("reason", reason);
                skipped.add(m);
            } else {
                // 口コミは残り(投稿者が空になる)、そのユーザーの予約は一緒に削除される(DBの設定)
                deleted += jdbc.update("DELETE FROM users WHERE user_id = ?", id);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("deleted", deleted);
        result.put("skipped", skipped);
        return result;
    }

    // ------------------------------------------------------------
    // パスワードの再発行(忘れたとき)。新しいパスワードをこの1回だけ返す
    // ------------------------------------------------------------
    public Map<String, Object> resetPassword(long id) {
        List<String> loginIds = jdbc.query(
                "SELECT login_id FROM users WHERE user_id = ?", (rs, rowNum) -> rs.getString("login_id"), id);
        if (loginIds.isEmpty()) {
            throw new UserNotFoundException("ユーザーが見つかりません。");
        }
        String password = PasswordGenerator.generate(PASSWORD_LENGTH);
        jdbc.update("UPDATE users SET user_password = ? WHERE user_id = ?", passwordEncoder.encode(password), id);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("loginId", loginIds.get(0));
        result.put("password", password);
        return result;
    }
}
