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

public class TextStatsTest {

    @Test
    public void emptyTextIsOneLineWithNoCharacters() {
        assertEquals(0, TextStats.characters(""));
        assertEquals(1, TextStats.lines(""));
    }

    @Test
    public void spacesAndLineBreaksCount() {
        assertEquals(5, TextStats.characters("a b\nc"));
        assertEquals(2, TextStats.lines("a b\nc"));
    }

    @Test
    public void trailingBreakStartsANewLine() {
        assertEquals(2, TextStats.lines("a\n"));
        assertEquals(3, TextStats.lines("\n\n"));
    }

    @Test
    public void emojiIsOneCharacter() {
        assertEquals(1, TextStats.characters("😀"));
        assertEquals(3, TextStats.characters("a😀b"));
    }

    @Test
    public void gutterHidesAboveTheLimit() {
        assertTrue(TextStats.showsGutter(TextStats.GUTTER_LIMIT));
        assertFalse(TextStats.showsGutter(TextStats.GUTTER_LIMIT + 1));
    }
}
