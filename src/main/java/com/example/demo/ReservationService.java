package com.example.demo;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * キャリアセンター予約の処理。
 * 「いつ予約できるか」のルールは ReservationRules、「同じ日時を二重に予約させない」のはDBの制約が担当する。
 */
@Service
public class ReservationService {

    /** 入力内容に問題がある(画面に message をそのまま表示する) */
    public static class InvalidReservationException extends RuntimeException {
        public InvalidReservationException(String message) {
            super(message);
        }
    }

    /** 同じ日時を、先に別の人が予約していた */
    public static class SlotTakenException extends RuntimeException {
        public SlotTakenException(String message) {
            super(message);
        }
    }

    /** キャンセルできる予約が見つからない */
    public static class ReservationNotFoundException extends RuntimeException {
        public ReservationNotFoundException(String message) {
            super(message);
        }
    }

    /** ログイン中のユーザーがDBにいない(削除された等) */
    public static class UserNotFoundException extends RuntimeException {
        public UserNotFoundException(String message) {
            super(message);
        }
    }

    private static final int MAX_CONTENT = 1000;

    private final JdbcTemplate jdbc;

    public ReservationService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ------------------------------------------------------------
    // カレンダー: 指定した月の、日ごとの ○(ok) / ×(ng)
    // ------------------------------------------------------------
    public Map<Integer, String> availability(int year, int month) {
        YearMonth ym;
        try {
            ym = YearMonth.of(year, month);
        } catch (DateTimeException e) {
            throw new InvalidReservationException("年月が正しくありません。");
        }

        Set<LocalDateTime> booked = findBooked(ym.atDay(1).atStartOfDay(), ym.plusMonths(1).atDay(1).atStartOfDay());
        LocalDateTime now = ReservationRules.now();

        Map<Integer, String> days = new LinkedHashMap<>();
        for (int day = 1; day <= ym.lengthOfMonth(); day++) {
            boolean ok = ReservationRules.hasAvailableSlot(ym.atDay(day), booked, now);
            days.put(day, ok ? "ok" : "ng");
        }
        return days;
    }

    // ------------------------------------------------------------
    // 1日の時間枠(空いているか)
    // ------------------------------------------------------------
    public List<Map<String, Object>> slots(String dateText) {
        LocalDate date = parseDate(dateText);
        Set<LocalDateTime> booked = findBooked(date.atStartOfDay(), date.plusDays(1).atStartOfDay());
        LocalDateTime now = ReservationRules.now();

        List<Map<String, Object>> slots = new ArrayList<>();
        for (LocalTime time : ReservationRules.SLOT_TIMES) {
            Map<String, Object> slot = new LinkedHashMap<>();
            slot.put("time", time.format(ReservationRules.TIME_FORMAT));
            slot.put("available", ReservationRules.isAvailable(date, time, booked, now));
            slots.add(slot);
        }
        return slots;
    }

    // ------------------------------------------------------------
    // 予約する
    // ------------------------------------------------------------
    public long create(String loginId, ReservationRequest req) {
        LocalDate date = parseDate(req.date());
        LocalTime time = parseTime(req.time());

        String content = req.content() == null ? null : req.content().trim();
        if (content != null && content.isEmpty()) {
            content = null;
        }
        if (content != null && content.length() > MAX_CONTENT) {
            throw new InvalidReservationException("相談内容は" + MAX_CONTENT + "文字以内で入力してください。");
        }

        String problem = ReservationRules.check(date, time, ReservationRules.now());
        if (problem != null) {
            throw new InvalidReservationException(problem);
        }

        int userId = findUserId(loginId);
        LocalDateTime startAt = LocalDateTime.of(date, time);
        String finalContent = content;

        try {
            // 同じ日時に有効な予約が既にあれば、DBが UNIQUE 制約で拒否する(同時に押されても二重にならない)
            KeyHolder keyHolder = new GeneratedKeyHolder();
            jdbc.update(con -> {
                PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO reservations (user_id, start_at, content) VALUES (?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS);
                ps.setInt(1, userId);
                ps.setObject(2, startAt);
                ps.setString(3, finalContent);
                return ps;
            }, keyHolder);

            Number key = keyHolder.getKey();
            return key == null ? -1 : key.longValue();

        } catch (DuplicateKeyException e) {
            throw new SlotTakenException("この時間は、先に別の方が予約しました。別の時間を選んでください。");
        }
    }

    // ------------------------------------------------------------
    // 自分の予約一覧(これから先のもの)
    // ------------------------------------------------------------
    public List<Map<String, Object>> myReservations(String loginId) {
        int userId = findUserId(loginId);
        return jdbc.query(
                "SELECT reservation_id, start_at, content FROM reservations "
                        + "WHERE user_id = ? AND status = 'BOOKED' AND start_at >= ? ORDER BY start_at",
                (rs, rowNum) -> {
                    LocalDateTime start = rs.getObject("start_at", LocalDateTime.class);
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("reservation_id"));
                    m.put("date", start.toLocalDate().toString());
                    m.put("time", start.toLocalTime().format(ReservationRules.TIME_FORMAT));
                    m.put("content", rs.getString("content"));
                    return m;
                },
                userId, ReservationRules.now());
    }

    // ------------------------------------------------------------
    // 自分の予約をキャンセルする(開始前のものだけ)
    // ------------------------------------------------------------
    public void cancel(String loginId, long reservationId) {
        int userId = findUserId(loginId);
        // user_id も条件に入れるので、他の人の予約はキャンセルできない
        int rows = jdbc.update(
                "UPDATE reservations SET status = 'CANCELED' "
                        + "WHERE reservation_id = ? AND user_id = ? AND status = 'BOOKED' AND start_at > ?",
                reservationId, userId, ReservationRules.now());
        if (rows == 0) {
            throw new ReservationNotFoundException(
                    "キャンセルできる予約が見つかりません。(すでにキャンセル済みか、開始時刻を過ぎています)");
        }
    }

    // ------------------------------------------------------------
    // 内部で使う処理
    // ------------------------------------------------------------

    /** 指定した期間で、有効な予約(BOOKED)が入っている日時 */
    private Set<LocalDateTime> findBooked(LocalDateTime from, LocalDateTime to) {
        // active_start_at は BOOKED のときだけ値が入る列(キャンセル済みは NULL なので自然に除外される)
        List<LocalDateTime> list = jdbc.query(
                "SELECT active_start_at FROM reservations WHERE active_start_at >= ? AND active_start_at < ?",
                (rs, rowNum) -> rs.getObject("active_start_at", LocalDateTime.class),
                from, to);
        return new HashSet<>(list);
    }

    private int findUserId(String loginId) {
        List<Integer> ids = jdbc.queryForList("SELECT user_id FROM users WHERE login_id = ?", Integer.class, loginId);
        if (ids.isEmpty()) {
            throw new UserNotFoundException("ユーザー情報が見つかりません。ログインし直してください。");
        }
        return ids.get(0);
    }

    private static LocalDate parseDate(String text) {
        if (text == null || text.isBlank()) {
            throw new InvalidReservationException("日付を選択してください。");
        }
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException e) {
            throw new InvalidReservationException("日付の形式が正しくありません。");
        }
    }

    private static LocalTime parseTime(String text) {
        if (text == null || text.isBlank()) {
            throw new InvalidReservationException("時間を選択してください。");
        }
        try {
            return LocalTime.parse(text.trim());
        } catch (DateTimeParseException e) {
            throw new InvalidReservationException("時間の形式が正しくありません。");
        }
    }
}
