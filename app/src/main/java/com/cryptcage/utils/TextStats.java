/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.utils;

public final class TextStats {

    public static final int GUTTER_LIMIT = 20_000;

    private TextStats() {
    }

    public static int characters(final CharSequence text) {
        return Character.codePointCount(text, 0, text.length());
    }

    public static int lines(final CharSequence text) {
        int lines = 1;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                lines++;
            }
        }
        return lines;
    }

    public static boolean showsGutter(final int lines) {
        return lines <= GUTTER_LIMIT;
    }
}
