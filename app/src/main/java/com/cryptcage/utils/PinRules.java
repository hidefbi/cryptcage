/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.utils;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;

public final class PinRules {

    public static final int MIN_DIGITS = 4;
    public static final int MAX_DIGITS = 8;
    public static final int MAX_FAILURES = 5;

    public static final int ITERATIONS = Cryptox.DEFAULT_ITERATIONS;

    public static final int LEGACY_ITERATIONS = Cryptox.MIN_ITERATIONS;

    private PinRules() {
    }

    public static boolean isValid(final String pin) {
        if (pin == null || pin.length() < MIN_DIGITS || pin.length() > MAX_DIGITS) {
            return false;
        }
        for (int i = 0; i < pin.length(); i++) {
            final char c = pin.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return true;
    }

    public static boolean shouldWipe(final int failures) {
        return failures >= MAX_FAILURES;
    }

    public static int attemptsLeft(final int failures) {
        return Math.max(0, MAX_FAILURES - failures);
    }

    public static byte[] hash(final char[] pin, final byte[] salt, final int iterations)
            throws GeneralSecurityException {
        return Cryptox.pbkdf2Sha256(pin, salt, iterations);
    }

    public static boolean matches(final byte[] expected, final byte[] actual) {
        return MessageDigest.isEqual(expected, actual);
    }
}
