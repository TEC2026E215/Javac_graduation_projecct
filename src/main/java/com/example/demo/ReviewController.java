package com.example.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Types;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
public class ReviewController {

    private static final Logger log = LoggerFactory.getLogger(ReviewController.class);
    private final JdbcTemplate jdbc;

    public ReviewController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // 1. 口コミ一覧取得（GET /api/reviews）
    @GetMapping("/api/reviews")
    public List<Map<String, Object>> getReviews() {
        String sql = """
            SELECT
                r.review_id,
                r.selection_phase,
                r.interview_format,
                r.atmosphere_duration,
                r.interview_questions,
                r.advice_for_juniors,
                DATE_FORMAT(r.created_at, '%Y-%m-%d') AS created_date,
                c.company_name,
                c.industry,
                c.company_location,
                c.starting_salary
            FROM reviews r
            INNER JOIN companies c ON r.company_id = c.company_id
            ORDER BY r.created_at DESC
            """;

        return jdbc.query(sql, (rs, rowNum) -> {
            Map<String, Object> item = new HashMap<>();
            item.put("id", rs.getInt("review_id"));
            item.put("company", rs.getString("company_name"));
            item.put("industry", rs.getString("industry"));
            item.put("location", rs.getString("company_location"));
            item.put("salary", rs.getInt("starting_salary"));
            item.put("phase", rs.getString("selection_phase"));
            item.put("format", rs.getString("interview_format"));
            item.put("date", rs.getString("created_date"));
            item.put("atmosphere", rs.getString("atmosphere_duration"));
            item.put("questions", rs.getString("interview_questions"));
            item.put("advice", rs.getString("advice_for_juniors"));
            return item;
        });
    }

    // 2. 口コミ新規登録（POST /api/reviews）
    @PostMapping("/api/reviews")
    @Transactional
    public ResponseEntity<Map<String, Object>> createReview(
            @RequestBody ReviewRequest req,
            Authentication auth) {

        Map<String, Object> res = new HashMap<>();

        if (req.getCompany() == null || req.getCompany().isBlank() ||
            req.getPhase() == null || req.getPhase().isBlank() ||
            req.getPlace() == null || req.getPlace().isBlank()) {
            res.put("success", false);
            res.put("message", "必須項目を入力してください。");
            return ResponseEntity.badRequest().body(res);
        }

        try {
            String loginId = auth.getName();
            Integer userId = jdbc.queryForObject(
                    "SELECT user_id FROM users WHERE login_id = ?",
                    Integer.class,
                    loginId
            );

            String companyName = req.getCompany().trim();
            List<Integer> companyIds = jdbc.query(
                    "SELECT company_id FROM companies WHERE company_name = ?",
                    (rs, rowNum) -> rs.getInt("company_id"),
                    companyName
            );

            int companyId;
            if (!companyIds.isEmpty()) {
                companyId = companyIds.get(0);
            } else {
                String insertCompanySql = """
                    INSERT INTO companies (company_name, industry, company_location, starting_salary)
                    VALUES (?, ?, ?, ?)
                    """;
                KeyHolder keyHolder = new GeneratedKeyHolder();
                jdbc.update(con -> {
                    PreparedStatement ps = con.prepareStatement(insertCompanySql, Statement.RETURN_GENERATED_KEYS);
                    ps.setString(1, companyName);
                    ps.setString(2, req.getIndustry());
                    ps.setString(3, req.getLocation());
                    if (req.getStartingSalary() != null) {
                        ps.setInt(4, req.getStartingSalary());
                    } else {
                        ps.setNull(4, Types.INTEGER);
                    }
                    return ps;
                }, keyHolder);
                companyId = keyHolder.getKey().intValue();
            }

            String insertReviewSql = """
                INSERT INTO reviews (
                    user_id, company_id, selection_phase, interview_format,
                    atmosphere_duration, interview_questions, advice_for_juniors
                ) VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
            jdbc.update(
                    insertReviewSql,
                    userId,
                    companyId,
                    req.getPhase(),
                    req.getPlace(),
                    req.getInterviewDetail(),
                    req.getInterviewContent(),
                    req.getAdvice()
            );

            res.put("success", true);
            res.put("message", "体験談を投稿しました！");
            return ResponseEntity.ok(res);

        } catch (DataAccessException e) {
            log.error("口コミ登録中にDBエラーが発生しました。", e);
            res.put("success", false);
            res.put("message", "データベースエラーが発生しました。");
            return ResponseEntity.internalServerError().body(res);
        }
    }
}
