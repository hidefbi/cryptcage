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
import android.text.style.ForegroundColorSpan;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.text.style.UnderlineSpan;

import com.cryptcage.utils.MarkdownParser;
import com.cryptcage.utils.MarkdownParser.Mark;
import com.cryptcage.utils.MarkdownParser.Token;

final class MarkupText {

    private static final int FLAGS = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE;

    private MarkupText() {
    }

    static void restyle(final Editable text, final int start, final int end, final int marker) {
        final int lo = lineStart(text, start);
        final int hi = lineEnd(text, end);
        for (final Object span : text.getSpans(lo, hi, Object.class)) {
            if (isMarkup(span) && text.getSpanStart(span) >= lo) {
                text.removeSpan(span);
            }
        }
        int at = lo;
        for (final String line : text.subSequence(lo, hi).toString().split("\n", -1)) {
            styleLine(text, line, at, marker);
            at += line.length() + 1;
        }
    }

    static int[] toggle(final Editable text, final int from, final int to, final Mark mark) {
        final int lo = lineStart(text, from);
        final String line = text.subSequence(lo, lineEnd(text, from)).toString();
        for (final Token token : MarkdownParser.tokens(line)) {
            if (token.mark != mark) {
                continue;
            }
            final int start = lo + token.start;
            final int close = lo + token.close;
            final int open = token.open;
            final boolean inside = from >= start + open && to <= close;
            final boolean around = from == start && to == close + open;
            if (inside || around) {
                text.delete(close, close + open);
                text.delete(start, start + open);
                return new int[] {
                        from - removed(from, start, close, open),
                        to - removed(to, start, close, open)};
            }
        }
        final String marker = mark.marker;
        text.insert(to, marker);
        text.insert(from, marker);
        return new int[] {from + marker.length(), to + marker.length()};
    }

    private static int removed(final int pos, final int start, final int close, final int open) {
        return (pos >= start + open ? open : 0) + (pos >= close + open ? open : 0);
    }

    private static void styleLine(final Editable text, final String line, final int at, final int marker) {
        final int after = Math.min(at + line.length() + 1, text.length());
        if (line.startsWith(MarkdownParser.RIGHT)) {
            text.setSpan(new AlignmentSpan.Standard(Layout.Alignment.ALIGN_OPPOSITE), at, after, FLAGS);
            text.setSpan(new ForegroundColorSpan(marker), at, at + MarkdownParser.RIGHT.length(), FLAGS);
        }
        for (final Token token : MarkdownParser.tokens(line)) {
            if (token.mark == Mark.LINK) {
                continue;
            }
            final int start = at + token.start;
            final int content = start + token.open;
            final int close = at + token.close;
            text.setSpan(new ForegroundColorSpan(marker), start, content, FLAGS);
            text.setSpan(new ForegroundColorSpan(marker), close, at + token.end, FLAGS);
            text.setSpan(style(token.mark), content, close, FLAGS);
        }
    }

    private static Object style(final Mark mark) {
        switch (mark) {
            case BOLD:
                return new StyleSpan(Typeface.BOLD);
            case ITALIC:
                return new StyleSpan(Typeface.ITALIC);
            case UNDERLINE:
                return new UnderlineSpan();
            case STRIKE:
                return new StrikethroughSpan();
            default:
                return new TypefaceSpan("monospace");
        }
    }

    private static boolean isMarkup(final Object span) {
        return span instanceof StyleSpan
                || span instanceof UnderlineSpan
                || span instanceof StrikethroughSpan
                || span instanceof TypefaceSpan
                || span instanceof ForegroundColorSpan
                || span instanceof AlignmentSpan;
    }

    private static int lineStart(final CharSequence text, final int pos) {
        int i = pos;
        while (i > 0 && text.charAt(i - 1) != '\n') {
            i--;
        }
        return i;
    }

    private static int lineEnd(final CharSequence text, final int pos) {
        int i = pos;
        while (i < text.length() && text.charAt(i) != '\n') {
            i++;
        }
        return i;
    }
}
