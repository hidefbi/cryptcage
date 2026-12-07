/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.utils;

public final class IdleRules {

    private IdleRules() {
    }

    public static boolean isExpired(final long idleMs, final long timeoutMs) {
        return timeoutMs > 0 && idleMs >= timeoutMs;
    }

    public static long remaining(final long idleMs, final long timeoutMs) {
        if (timeoutMs <= 0) {
            return 0;
        }
        return Math.max(0, timeoutMs - idleMs);
    }
}
