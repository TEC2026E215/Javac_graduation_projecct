package com.example.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 教員用: 口コミの一覧(投稿者つき)と削除。
 *
 *   GET    /api/teacher/reviews        口コミの一覧(投稿者のID・氏名つき)
 *   DELETE /api/teacher/reviews/{id}   口コミの削除
 */
@RestController
@RequestMapping("/api/teacher/reviews")
public class TeacherReviewController {

    private static final Logger log = LoggerFactory.getLogger(TeacherReviewController.class);

    private final JdbcTemplate jdbc;

    public TeacherReviewController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    public Map<String, Object> list() {
        String sql = "SELECT r.review_id, r.selection_phase, r.interview_format, r.atmosphere_duration, "
                + "r.interview_questions, r.advice_for_juniors, DATE_FORMAT(r.created_at, '%Y-%m-%d') AS created_date, "
                + "c.company_name, c.industry, c.company_location, c.starting_salary, "
                + "u.login_id, u.user_name "
                + "FROM reviews r "
                + "INNER JOIN companies c ON r.company_id = c.company_id "
                + "LEFT JOIN users u ON r.user_id = u.user_id "    // 投稿者が削除済みでも、口コミは表示する
                + "ORDER BY r.created_at DESC, r.review_id DESC";

        List<Map<String, Object>> reviews = jdbc.query(sql, (rs, rowNum) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", rs.getLong("review_id"));
            m.put("company", rs.getString("company_name"));
            m.put("industry", rs.getString("industry"));
            m.put("location", rs.getString("company_location"));
            m.put("salary", rs.getObject("starting_salary"));      // 未入力なら null のまま返す
            m.put("phase", rs.getString("selection_phase"));
            m.put("format", rs.getString("interview_format"));
            m.put("date", rs.getString("created_date"));
            m.put("atmosphere", rs.getString("atmosphere_duration"));
            m.put("questions", rs.getString("interview_questions"));
            m.put("advice", rs.getString("advice_for_juniors"));
            m.put("posterLoginId", rs.getString("login_id"));      // 投稿者が削除済みなら null
            m.put("posterName", rs.getString("user_name"));
            return m;
        });

        Map<String, Object> body = ApiBody.of(true, null);
        body.put("reviews", reviews);
        return body;
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable("id") long id) {
        int rows = jdbc.update("DELETE FROM reviews WHERE review_id = ?", id);
        if (rows == 0) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiBody.of(false, "口コミが見つかりません。(すでに削除されています)"));
        }
        return ResponseEntity.status(HttpStatus.OK).body(ApiBody.of(true, "口コミを削除しました。"));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Map<String, Object>> handleDb(DataAccessException e) {
        log.error("口コミの管理中にDBエラーが発生しました。", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiBody.of(false, "データベースエラーが発生しました。"));
    }
}
