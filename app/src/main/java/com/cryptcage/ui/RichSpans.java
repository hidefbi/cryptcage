/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.ui;

import android.graphics.Typeface;
import android.text.Editable;
import android.text.Layout;
import android.text.Spanned;
import android.text.style.AlignmentSpan;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.text.style.UnderlineSpan;

import com.cryptcage.utils.RichText;

final class RichSpans {

    private static final int FLAGS = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE;

    private RichSpans() {
    }

    static void apply(final Editable text, final RichText rich) {
        apply(text, rich, 0, text.length());
    }

    static void apply(final Editable text, final RichText rich, final int from, final int to) {
        final String plain = rich.text();
        int lo = Math.min(from, plain.length());
        while (lo > 0 && plain.charAt(lo - 1) != '\n') {
            lo--;
        }
        int hi = Math.min(to, plain.length());
        while (hi < plain.length() && plain.charAt(hi) != '\n') {
            hi++;
        }
        for (final Object span : text.getSpans(lo, hi, Object.class)) {
            if (isOurs(span) && text.getSpanStart(span) >= lo && text.getSpanEnd(span) <= hi) {
                text.removeSpan(span);
            }
        }
        int start = lo;
        while (true) {
            int end = start;
            while (end < plain.length() && plain.charAt(end) != '\n') {
                end++;
            }
            line(text, rich, start, end);
            if (end >= hi) {
                return;
            }
            start = end + 1;
        }
    }

    private static void line(final Editable text, final RichText rich, final int start, final int end) {
        if (start < end && (rich.style(start) & RichText.RIGHT) != 0) {
            text.setSpan(new AlignmentSpan.Standard(Layout.Alignment.ALIGN_OPPOSITE), start, end, FLAGS);
        }
        int at = start;
        while (at < end) {
            final int bits = rich.style(at) & RichText.INLINE;
            int next = at + 1;
            while (next < end && (rich.style(next) & RichText.INLINE) == bits) {
                next++;
            }
            marks(text, at, next, bits);
            at = next;
        }
    }

    private static void marks(final Editable text, final int from, final int to, final int bits) {
        if ((bits & RichText.BOLD) != 0) {
            text.setSpan(new StyleSpan(Typeface.BOLD), from, to, FLAGS);
        }
        if ((bits & RichText.ITALIC) != 0) {
            text.setSpan(new StyleSpan(Typeface.ITALIC), from, to, FLAGS);
        }
        if ((bits & RichText.UNDERLINE) != 0) {
            text.setSpan(new UnderlineSpan(), from, to, FLAGS);
        }
        if ((bits & RichText.STRIKE) != 0) {
            text.setSpan(new StrikethroughSpan(), from, to, FLAGS);
        }
    }

    private static boolean isOurs(final Object span) {
        return span instanceof StyleSpan || span instanceof UnderlineSpan
                || span instanceof StrikethroughSpan || span instanceof AlignmentSpan;
    }
}
