package com.example.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * キャリアセンター予約API。
 *
 *   GET    /api/reservations/availability?year=2026&month=12  カレンダーの ○/× (日ごと)
 *   GET    /api/reservations/slots?date=2026-12-10             その日の時間枠
 *   POST   /api/reservations                                   予約する {date, time, content}
 *   GET    /api/reservations/me                                自分の予約一覧(これから先)
 *   DELETE /api/reservations/{id}                              自分の予約をキャンセル
 *
 * 予約する人は、画面から送られた値ではなく、ログイン中のユーザー(authentication)から決める。
 */
@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private static final Logger log = LoggerFactory.getLogger(ReservationController.class);

    private final ReservationService service;

    public ReservationController(ReservationService service) {
        this.service = service;
    }

    @GetMapping("/availability")
    public Map<String, Object> availability(@RequestParam("year") int year, @RequestParam("month") int month) {
        Map<String, Object> body = body(true, null);
        body.put("year", year);
        body.put("month", month);
        body.put("days", service.availability(year, month));
        return body;
    }

    @GetMapping("/slots")
    public Map<String, Object> slots(@RequestParam("date") String date) {
        Map<String, Object> body = body(true, null);
        body.put("date", date);
        body.put("slots", service.slots(date));
        return body;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(
            @RequestBody ReservationRequest request, Authentication authentication) {
        long id = service.create(authentication.getName(), request);
        Map<String, Object> body = body(true, "予約しました。");
        body.put("reservationId", id);
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @GetMapping("/me")
    public Map<String, Object> mine(Authentication authentication) {
        Map<String, Object> body = body(true, null);
        body.put("reservations", service.myReservations(authentication.getName()));
        return body;
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> cancel(@PathVariable("id") long id, Authentication authentication) {
        service.cancel(authentication.getName(), id);
        return body(true, "予約をキャンセルしました。");
    }

    // ---------------- エラーの返し方 ----------------

    @ExceptionHandler(ReservationService.InvalidReservationException.class)
    public ResponseEntity<Map<String, Object>> handleInvalid(ReservationService.InvalidReservationException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body(false, e.getMessage()));
    }

    @ExceptionHandler(ReservationService.SlotTakenException.class)
    public ResponseEntity<Map<String, Object>> handleTaken(ReservationService.SlotTakenException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body(false, e.getMessage()));
    }

    @ExceptionHandler(ReservationService.ReservationNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(ReservationService.ReservationNotFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body(false, e.getMessage()));
    }

    @ExceptionHandler(ReservationService.UserNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNoUser(ReservationService.UserNotFoundException e) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(body(false, e.getMessage()));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Map<String, Object>> handleDb(DataAccessException e) {
        log.error("予約の処理中にDBエラーが発生しました。", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(body(false, "データベースエラーが発生しました。"));
    }

    private static Map<String, Object> body(boolean success, String message) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("success", success);
        if (message != null) {
            map.put("message", message);
        }
        return map;
    }
}
