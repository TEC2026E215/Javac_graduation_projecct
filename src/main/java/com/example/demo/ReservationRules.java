package com.example.demo;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Set;

/**
 * キャリアセンター予約のルール(いつ予約できるか)。
 * Spring や DB を使わない部品なので、ここを直せば予約できる日時を変えられる。
 */
public final class ReservationRules {

    private ReservationRules() {
    }

    /** 日本時間。EC2のサーバーはUTCのことがあるので、「今」は必ずこれで求める */
    public static final ZoneId ZONE = ZoneId.of("Asia/Tokyo");

    /** 予約枠の開始時刻(1枠60分)。昼休みの12時台は枠なし。受付時間 9:00〜17:00 に合わせた仮の設定 */
    public static final List<LocalTime> SLOT_TIMES = List.of(
            LocalTime.of(9, 0), LocalTime.of(10, 0), LocalTime.of(11, 0),
            LocalTime.of(13, 0), LocalTime.of(14, 0), LocalTime.of(15, 0), LocalTime.of(16, 0));

    /** 予約を受け付ける曜日(平日のみ) */
    private static final Set<DayOfWeek> OPEN_DAYS = Set.of(
            DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY);

    /** 予約できる期間: 今月を含めて3か月先の月末まで(予約画面のカレンダーと同じ) */
    public static final int MONTHS_AHEAD = 2;

    public static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_JP = DateTimeFormatter.ofPattern("yyyy年M月d日");

    /** 日本時間の現在日時 */
    public static LocalDateTime now() {
        return LocalDateTime.now(ZONE);
    }

    public static boolean isOpenDay(LocalDate date) {
        return OPEN_DAYS.contains(date.getDayOfWeek());
    }

    /** 予約できる最後の日 */
    public static LocalDate lastBookableDate(LocalDateTime now) {
        return now.toLocalDate().plusMonths(MONTHS_AHEAD).with(TemporalAdjusters.lastDayOfMonth());
    }

    /**
     * ルールの上で、その日時を予約できるかを調べる(他の人が予約済みかどうかは見ない)。
     *
     * @return 予約できるなら null。できないなら、画面に表示する理由
     */
    public static String check(LocalDate date, LocalTime time, LocalDateTime now) {
        if (!isOpenDay(date)) {
            return "この日は予約を受け付けていません(土・日)。";
        }
        if (!SLOT_TIMES.contains(time)) {
            return "選べない時間です。表示された時間から選んでください。";
        }
        if (!LocalDateTime.of(date, time).isAfter(now)) {
            return "過ぎた日時は予約できません。";
        }
        LocalDate last = lastBookableDate(now);
        if (date.isAfter(last)) {
            return "予約できるのは" + last.format(DATE_JP) + "までです。";
        }
        return null;
    }

    public static boolean isBookable(LocalDate date, LocalTime time, LocalDateTime now) {
        return check(date, time, now) == null;
    }

    /** ルール上予約でき、かつ他の人が予約していない枠か */
    public static boolean isAvailable(LocalDate date, LocalTime time, Set<LocalDateTime> booked, LocalDateTime now) {
        return isBookable(date, time, now) && !booked.contains(LocalDateTime.of(date, time));
    }

    /** その日に、空いている枠が1つでもあるか(カレンダーの ○ / × の判定) */
    public static boolean hasAvailableSlot(LocalDate date, Set<LocalDateTime> booked, LocalDateTime now) {
        for (LocalTime time : SLOT_TIMES) {
            if (isAvailable(date, time, booked, now)) {
                return true;
            }
        }
        return false;
    }
}
