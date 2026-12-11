/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.utils;

import static org.junit.Assert.assertEquals;

import com.cryptcage.utils.MarkdownParser.Mark;

import org.junit.Test;

public class MarkupEditTest {

    private static final Mark[] MARKS = {Mark.BOLD, Mark.ITALIC, Mark.UNDERLINE, Mark.STRIKE};

    private static String apply(final String text, final MarkupEdit.Plan plan) {
        final StringBuilder out = new StringBuilder(text);
        for (final MarkupEdit.Edit edit : plan.edits) {
            out.replace(edit.at, edit.at + edit.remove, edit.insert);
        }
        return out.toString();
    }

    @Test
    public void singleLineRoundTrip() {
        final MarkupEdit.Plan on = MarkupEdit.plan("abc", 0, 3, Mark.BOLD);
        assertEquals("**abc**", apply("abc", on));
        assertEquals(2, on.selFrom);
        assertEquals(5, on.selTo);
        final MarkupEdit.Plan off = MarkupEdit.plan("**abc**", on.selFrom, on.selTo, Mark.BOLD);
        assertEquals("abc", apply("**abc**", off));
        assertEquals(0, off.selFrom);
        assertEquals(3, off.selTo);
    }

    @Test
    public void multiLineRoundTripForEveryMark() {
        for (final Mark mark : MARKS) {
            final String m = mark.marker;
            final String wrapped = m + "abc" + m + "\n" + m + "def" + m;
            final MarkupEdit.Plan on = MarkupEdit.plan("abc\ndef", 0, 7, mark);
            assertEquals(wrapped, apply("abc\ndef", on));
            assertEquals(m.length(), on.selFrom);
            assertEquals(wrapped.length() - m.length(), on.selTo);
            final MarkupEdit.Plan off = MarkupEdit.plan(wrapped, on.selFrom, on.selTo, mark);
            assertEquals("abc\ndef", apply(wrapped, off));
            assertEquals(0, off.selFrom);
            assertEquals(7, off.selTo);
            final MarkupEdit.Plan again = MarkupEdit.plan("abc\ndef", off.selFrom, off.selTo, mark);
            assertEquals(wrapped, apply("abc\ndef", again));
        }
    }

    @Test
    public void blankLineIsSkipped() {
        final MarkupEdit.Plan on = MarkupEdit.plan("abc\n\ndef", 0, 8, Mark.ITALIC);
        assertEquals("*abc*\n\n*def*", apply("abc\n\ndef", on));
        final MarkupEdit.Plan off = MarkupEdit.plan("*abc*\n\n*def*", on.selFrom, on.selTo, Mark.ITALIC);
        assertEquals("abc\n\ndef", apply("*abc*\n\n*def*", off));
    }

    @Test
    public void mixedLinesAreWrappedThenUnwrapped() {
        final MarkupEdit.Plan on = MarkupEdit.plan("**abc**\ndef", 0, 11, Mark.BOLD);
        assertEquals("**abc**\n**def**", apply("**abc**\ndef", on));
        assertEquals(0, on.selFrom);
        assertEquals(13, on.selTo);
        final MarkupEdit.Plan off = MarkupEdit.plan("**abc**\n**def**", on.selFrom, on.selTo, Mark.BOLD);
        assertEquals("abc\ndef", apply("**abc**\n**def**", off));
    }

    @Test
    public void cursorInsertsPairAndEmptyPairIsRemoved() {
        final MarkupEdit.Plan insert = MarkupEdit.plan("ab cd", 2, 2, Mark.BOLD);
        assertEquals("ab**** cd", apply("ab cd", insert));
        assertEquals(4, insert.selFrom);
        final MarkupEdit.Plan remove = MarkupEdit.plan("a****b", 3, 3, Mark.BOLD);
        assertEquals("ab", apply("a****b", remove));
        assertEquals(1, remove.selFrom);
    }

    @Test
    public void cursorInsideMarkedTextRemovesMarks() {
        final MarkupEdit.Plan remove = MarkupEdit.plan("**abc**", 4, 4, Mark.BOLD);
        assertEquals("abc", apply("**abc**", remove));
    }
}
