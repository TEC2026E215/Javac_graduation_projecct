package com.example.demo;

import java.util.Set;
import java.util.regex.Pattern;

/** ユーザー登録の入力ルール(Springを使わない部品)。 */
public final class UserRules {

    private UserRules() {
    }

    public static final String STUDENT = "STUDENT";
    public static final String TEACHER = "TEACHER";
    public static final Set<String> ROLES = Set.of(STUDENT, TEACHER);

    public static final int MAX_NAME = 100;
    public static final int MIN_YEAR = 2000;
    public static final int MAX_YEAR = 2100;

    /** 1回の登録で受け付ける人数(パスワードのハッシュ化に時間がかかるため) */
    public static final int MAX_ROWS = 200;

    /** ログインID: 英数字と . _ @ - の3〜50文字(学籍番号・教員IDなど) */
    private static final Pattern LOGIN_ID = Pattern.compile("^[A-Za-z0-9._@-]{3,50}$");

    /**
     * 1人分の入力を調べる。
     *
     * @return 問題なければ null。あれば、画面に表示する理由
     */
    public static String validate(String role, String loginId, String name, Integer graduationYear) {
        if (loginId == null || !LOGIN_ID.matcher(loginId).matches()) {
            return "ログインIDは、英数字と . _ @ - の3〜50文字で入力してください。";
        }
        if (name == null || name.isEmpty()) {
            return "氏名を入力してください。";
        }
        if (name.length() > MAX_NAME) {
            return "氏名は" + MAX_NAME + "文字以内で入力してください。";
        }
        if (STUDENT.equals(role)) {
            if (graduationYear == null || graduationYear < MIN_YEAR || graduationYear > MAX_YEAR) {
                return "学生は、卒業予定年(" + MIN_YEAR + "〜" + MAX_YEAR + ")が必要です。";
            }
        } else if (graduationYear != null) {
            return "教員には卒業予定年を指定できません。";
        }
        return null;
    }

    /** LIKE検索で、% _ \ をただの文字として扱うための変換 */
    public static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
