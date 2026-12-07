package com.example.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 教員用: キャリアセンター予約の一覧(全員分・これから先のもの)。
 *
 *   GET /api/teacher/reservations
 */
@RestController
@RequestMapping("/api/teacher/reservations")
public class TeacherReservationController {

    private static final Logger log = LoggerFactory.getLogger(TeacherReservationController.class);

    private final JdbcTemplate jdbc;

    public TeacherReservationController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    public Map<String, Object> list() {
        List<Map<String, Object>> reservations = jdbc.query(
                "SELECT r.reservation_id, r.start_at, r.content, u.login_id, u.user_name "
                        + "FROM reservations r INNER JOIN users u ON r.user_id = u.user_id "
                        + "WHERE r.status = 'BOOKED' AND r.start_at >= ? ORDER BY r.start_at",
                (rs, rowNum) -> {
                    LocalDateTime start = rs.getObject("start_at", LocalDateTime.class);
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("reservation_id"));
                    m.put("date", start.toLocalDate().toString());
                    m.put("time", start.toLocalTime().format(ReservationRules.TIME_FORMAT));
                    m.put("content", rs.getString("content"));
                    m.put("loginId", rs.getString("login_id"));
                    m.put("name", rs.getString("user_name"));
                    return m;
                },
                ReservationRules.now());

        Map<String, Object> body = ApiBody.of(true, null);
        body.put("reservations", reservations);
        return body;
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Map<String, Object>> handleDb(DataAccessException e) {
        log.error("予約一覧の取得中にDBエラーが発生しました。", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiBody.of(false, "データベースエラーが発生しました。"));
    }
}
