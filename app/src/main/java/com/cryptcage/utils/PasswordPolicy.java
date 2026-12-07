/*
 * Copyright (C) Ludovico de Nittis
 * Modified by hidefbi, 2026. The changes are listed in NOTICE.md.
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.utils;

import java.util.Locale;

public final class PasswordPolicy {

    public static final int MIN_LENGTH = 12;

    private static final int REPEAT_LIMIT = 4;

    private static final int RUN_LIMIT = 4;

    private static final int CONTAINS_MIN = 7;

    private static final String[] KEYBOARD_ROWS = {
        "1234567890",
        "qwertyuiop",
        "asdfghjkl",
        "zxcvbnm",
        "qwertzuiop",
        "azertyuiop",
    };

    private static final String[] COMMON_WORDS = {
        "password", "qwerty", "qwertyuiop", "letmein", "welcome", "monkey", "dragon",
        "sunshine", "iloveyou", "princess", "football", "baseball", "superman", "starwars",
        "trustno", "shadow", "master", "batman", "michael", "jessica", "computer", "internet",
        "freedom", "whatever", "login", "admin", "administrator", "secret", "ninja", "hello",
        "hottie", "loveme", "lovely", "mustang", "access", "flower", "summer", "winter",
        "soccer", "basketball", "hockey", "pepper", "ginger", "cookie", "chocolate", "cheese",
        "banana", "orange", "purple", "yankees", "jordan", "harley", "ranger", "thomas",
        "robert", "jennifer", "charlie", "andrew", "daniel", "joshua", "hunter", "buster",
        "tigger", "killer", "matrix", "asdfgh", "asdfghjkl", "zxcvbnm", "qazwsx", "passwd",
        "changeme", "default", "guest", "toor", "abcdef", "abcdefg", "forever", "nothing",
        "iloveu", "trustme", "happy", "sexy", "baby", "angel", "tiger", "maggie",
        "woaini", "wodemima", "mima", "jiayou", "aini",
    };

    public enum Result {
        OK,
        TOO_SHORT,
        COMMON,
        TOO_SIMPLE
    }

    private PasswordPolicy() {
    }

    public static Result check(final String password) {
        if (password == null) {
            return Result.TOO_SHORT;
        }
        final int length = password.codePointCount(0, password.length());
        if (length < MIN_LENGTH) {
            return Result.TOO_SHORT;
        }
        if (isCommon(password)) {
            return Result.COMMON;
        }
        if (isPredictable(password)) {
            return Result.TOO_SIMPLE;
        }
        return Result.OK;
    }

    static boolean isCommon(final String password) {
        final String core = core(password);
        if (core.isEmpty()) {
            return false;
        }
        for (String word : COMMON_WORDS) {
            if (core.equals(word)) {
                return true;
            }
            if (word.length() >= CONTAINS_MIN && core.contains(word)) {
                return true;
            }
        }
        return false;
    }

    static boolean isPredictable(final String password) {
        final String lower = password.toLowerCase(Locale.ROOT);
        return hasRepeat(lower, REPEAT_LIMIT)
                || hasSequence(lower, RUN_LIMIT)
                || hasKeyboardRun(lower, RUN_LIMIT)
                || isBlockRepeat(lower);
    }

    private static String core(final String password) {
        final StringBuilder out = new StringBuilder(password.length());
        final String lower = password.toLowerCase(Locale.ROOT);
        for (int i = 0; i < lower.length(); i++) {
            final char c = lower.charAt(i);
            final char letter;
            switch (c) {
                case '0':
                    letter = 'o';
                    break;
                case '1':
                case '!':
                    letter = 'i';
                    break;
                case '3':
                    letter = 'e';
                    break;
                case '4':
                case '@':
                    letter = 'a';
                    break;
                case '5':
                case '$':
                    letter = 's';
                    break;
                case '7':
                    letter = 't';
                    break;
                default:
                    letter = c;
                    break;
            }
            if (letter >= 'a' && letter <= 'z') {
                out.append(letter);
            }
        }
        return out.toString();
    }

    private static boolean hasRepeat(final String s, final int count) {
        int run = 0;
        for (int i = 0; i < s.length(); i++) {
            run = i > 0 && s.charAt(i) == s.charAt(i - 1) ? run + 1 : 1;
            if (run >= count) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasSequence(final String s, final int count) {
        int run = 1;
        int direction = 0;
        for (int i = 1; i < s.length(); i++) {
            final char previous = s.charAt(i - 1);
            final char current = s.charAt(i);
            final int step = current - previous;
            final boolean stepped = (step == 1 || step == -1)
                    && isAlphanumeric(previous) && isAlphanumeric(current);
            if (stepped && (direction == 0 || step == direction)) {
                direction = step;
                run++;
            } else if (stepped) {
                direction = step;
                run = 2;
            } else {
                direction = 0;
                run = 1;
            }
            if (run >= count) {
                return true;
            }
        }
        return false;
    }

    private static boolean isAlphanumeric(final char c) {
        return (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9');
    }

    private static boolean hasKeyboardRun(final String s, final int count) {
        for (String row : KEYBOARD_ROWS) {
            final String reversed = new StringBuilder(row).reverse().toString();
            for (int i = 0; i + count <= s.length(); i++) {
                final String window = s.substring(i, i + count);
                if (row.contains(window) || reversed.contains(window)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isBlockRepeat(final String s) {
        final int length = s.length();
        for (int size = 1; size <= length / 2; size++) {
            if (length % size != 0) {
                continue;
            }
            final String block = s.substring(0, size);
            boolean same = true;
            for (int i = size; i < length && same; i += size) {
                same = s.startsWith(block, i);
            }
            if (same) {
                return true;
            }
        }
        return false;
    }
}
