/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.utils;

public final class RichEdit {

    private final RichText text;
    private int pendingAt = -1;
    private int pending;

    public RichEdit(final RichText text) {
        this.text = text;
    }

    public RichText text() {
        return text;
    }

    public int bits(final int at) {
        int bits = at > 0 ? text.style(at - 1) : 0;
        if (pendingAt == at) {
            bits = (bits & ~RichText.INLINE) | pending;
        }
        return bits;
    }

    public void input(final int from, final int to, final CharSequence ins) {
        text.replace(from, to, ins, bits(from));
        pendingAt = -1;
    }

    public void toggle(final int from, final int to, final int bit) {
        if (from == to) {
            pending = (bits(from) ^ bit) & RichText.INLINE;
            pendingAt = from;
        } else {
            text.toggle(from, to, bit);
            pendingAt = -1;
        }
    }

    public boolean active(final int from, final int to, final int bit) {
        return from == to ? (bits(from) & bit) != 0 : text.all(from, to, bit);
    }

    public void align(final int from, final int to, final boolean right) {
        text.right(from, to, right);
    }
}
