/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RichEditTest {

    @Test
    public void typingInheritsTheStyleBeforeTheCaret() {
        final RichText text = RichText.plain("ab");
        text.toggle(0, 2, RichText.BOLD);
        final RichEdit edit = new RichEdit(text);
        edit.input(2, 2, "c");
        assertEquals("abc", text.text());
        assertEquals(RichText.BOLD, text.style(2));
    }

    @Test
    public void replacingASelectionKeepsTheStyleOfTheCharBefore() {
        final RichText text = RichText.plain("abc");
        text.toggle(0, 3, RichText.ITALIC);
        final RichEdit edit = new RichEdit(text);
        edit.input(1, 2, "X");
        assertEquals("aXc", text.text());
        assertEquals("*aXc*", text.toMarkdown());
    }

    @Test
    public void caretToggleSetsTheStyleForTheNextInput() {
        final RichText text = RichText.plain("ab");
        final RichEdit edit = new RichEdit(text);
        edit.toggle(2, 2, RichText.BOLD);
        assertTrue(edit.active(2, 2, RichText.BOLD));
        edit.input(2, 2, "c");
        assertEquals(RichText.BOLD, text.style(2));
    }

    @Test
    public void caretToggleTwiceCancels() {
        final RichText text = RichText.plain("ab");
        final RichEdit edit = new RichEdit(text);
        edit.toggle(2, 2, RichText.UNDERLINE);
        edit.toggle(2, 2, RichText.UNDERLINE);
        edit.input(2, 2, "c");
        assertEquals(0, text.style(2));
    }

    @Test
    public void caretToggleOffTurnsOffInheritedStyle() {
        final RichText text = RichText.plain("ab");
        text.toggle(0, 2, RichText.BOLD);
        final RichEdit edit = new RichEdit(text);
        edit.toggle(2, 2, RichText.BOLD);
        edit.input(2, 2, "c");
        assertEquals(0, text.style(2) & RichText.BOLD);
        assertEquals(RichText.BOLD, text.style(1));
    }

    @Test
    public void pendingStyleDoesNotLeakAfterTheCaretMoves() {
        final RichText text = RichText.plain("ab");
        final RichEdit edit = new RichEdit(text);
        edit.toggle(2, 2, RichText.STRIKE);
        edit.input(0, 0, "x");
        edit.input(3, 3, "y");
        assertEquals(0, text.style(3) & RichText.STRIKE);
    }

    @Test
    public void rangeToggleAppliesToTheWholeRange() {
        final RichText text = RichText.plain("ab\ncd");
        final RichEdit edit = new RichEdit(text);
        edit.toggle(0, 5, RichText.BOLD);
        assertTrue(edit.active(0, 5, RichText.BOLD));
        assertEquals("**ab**\n**cd**", text.toMarkdown());
    }

    @Test
    public void alignmentFollowsTheLineWhenYouPressEnter() {
        final RichText text = RichText.plain("a");
        final RichEdit edit = new RichEdit(text);
        edit.align(0, 1, true);
        edit.input(1, 1, "\n");
        edit.input(2, 2, "b");
        assertEquals(":right a\n:right b", text.toMarkdown());
    }

    @Test
    public void emptyRangeIsNotActive() {
        final RichEdit edit = new RichEdit(RichText.plain(""));
        assertFalse(edit.active(0, 0, RichText.BOLD));
    }
}
