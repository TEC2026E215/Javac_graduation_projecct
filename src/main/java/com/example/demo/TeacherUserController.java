package com.example.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 教員用: ユーザーの一覧・登録・削除・パスワード再発行。
 * /api/teacher/** は、SecurityConfig で TEACHER(教員)だけに許可している。
 *
 *   GET  /api/teacher/users?role=&keyword=&graduatedBy=   一覧
 *   POST /api/teacher/users                               登録 {role, users:[{loginId, name, graduationYear}]}
 *   POST /api/teacher/users/delete                        削除 {ids:[...]}
 *   POST /api/teacher/users/{id}/reset-password           パスワードの再発行
 */
@RestController
@RequestMapping("/api/teacher/users")
public class TeacherUserController {

    public record RegisterRequest(String role, List<TeacherUserService.NewUser> users) {
    }

    public record DeleteRequest(List<Long> ids) {
    }

    private static final Logger log = LoggerFactory.getLogger(TeacherUserController.class);

    private final TeacherUserService service;

    public TeacherUserController(TeacherUserService service) {
        this.service = service;
    }

    @GetMapping
    public Map<String, Object> list(
            @RequestParam(value = "role", required = false) String role,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "graduatedBy", required = false) Integer graduatedBy) {
        Map<String, Object> body = ApiBody.of(true, null);
        body.put("users", service.list(role, keyword, graduatedBy));
        return body;
    }

    @PostMapping
    public Map<String, Object> register(@RequestBody RegisterRequest request) {
        List<Map<String, Object>> results = service.register(request.role(), request.users());

        int created = 0;
        for (Map<String, Object> r : results) {
            if ("created".equals(r.get("status"))) {
                created++;
            }
        }
        int failed = results.size() - created;

        Map<String, Object> body = ApiBody.of(created > 0,
                created + "人を登録しました。" + (failed > 0 ? "(登録できなかった人: " + failed + "人)" : ""));
        body.put("created", created);
        body.put("failed", failed);
        body.put("results", results);
        return body;
    }

    @PostMapping("/delete")
    public Map<String, Object> delete(@RequestBody DeleteRequest request, Authentication authentication) {
        Map<String, Object> result = service.delete(request.ids(), authentication.getName());
        int deleted = (Integer) result.get("deleted");
        List<?> skipped = (List<?>) result.get("skipped");

        Map<String, Object> body = ApiBody.of(deleted > 0,
                deleted + "人を削除しました。" + (skipped.isEmpty() ? "" : "(削除できなかった人: " + skipped.size() + "人)"));
        body.put("deleted", deleted);
        body.put("skipped", skipped);
        return body;
    }

    @PostMapping("/{id}/reset-password")
    public Map<String, Object> resetPassword(@PathVariable("id") long id) {
        Map<String, Object> result = service.resetPassword(id);
        Map<String, Object> body = ApiBody.of(true, "パスワードを再発行しました。");
        body.put("loginId", result.get("loginId"));
        body.put("password", result.get("password"));
        return body;
    }

    // ---------------- エラーの返し方 ----------------

    @ExceptionHandler(TeacherUserService.InvalidRequestException.class)
    public ResponseEntity<Map<String, Object>> handleInvalid(TeacherUserService.InvalidRequestException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiBody.of(false, e.getMessage()));
    }

    @ExceptionHandler(TeacherUserService.UserNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(TeacherUserService.UserNotFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiBody.of(false, e.getMessage()));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Map<String, Object>> handleDb(DataAccessException e) {
        log.error("ユーザー管理の処理中にDBエラーが発生しました。", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiBody.of(false, "データベースエラーが発生しました。"));
    }
}
