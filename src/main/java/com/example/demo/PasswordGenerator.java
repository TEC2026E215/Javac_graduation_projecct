package com.example.demo;

import java.security.SecureRandom;

/** 初期パスワードを自動で作る(Springを使わない部品)。 */
public final class PasswordGenerator {

    private PasswordGenerator() {
    }

    // 読み間違えやすい文字(0 O 1 l I)を除いてある
    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnpqrstuvwxyz";
    private static final String DIGIT = "23456789";
    private static final String ALL = UPPER + LOWER + DIGIT;

    private static final SecureRandom RANDOM = new SecureRandom();

    /** 英大文字・英小文字・数字を、それぞれ1文字以上含むパスワードを作る */
    public static String generate(int length) {
        if (length < 8) {
            throw new IllegalArgumentException("パスワードは8文字以上にしてください。");
        }
        while (true) {
            StringBuilder sb = new StringBuilder(length);
            for (int i = 0; i < length; i++) {
                sb.append(ALL.charAt(RANDOM.nextInt(ALL.length())));
            }
            String password = sb.toString();
            if (contains(password, UPPER) && contains(password, LOWER) && contains(password, DIGIT)) {
                return password;
            }
        }
    }

    private static boolean contains(String text, String chars) {
        for (int i = 0; i < text.length(); i++) {
            if (chars.indexOf(text.charAt(i)) >= 0) {
                return true;
            }
        }
        return false;
    }
}
