package com.example.demo;

/**
 * 予約APIで受け取るJSON。
 * date は "2026-12-10"、time は "10:00" の形式。content は相談内容(任意)。
 */
public record ReservationRequest(String date, String time, String content) {
}
