/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.io.IOException;

import org.junit.Test;

public class RichTextTest {

    @Test
    public void legacyNotesRoundTrip() {
        final String[] notes = {
            "plain text",
            "**a** *b* ++c++ ~~d~~",
            "***a***",
            "a * b",
            "**a *b* c**",
            "# **title**",
            "- item **x**",
            "1. one\n2. two",
            "line one\n\nline three",
            ":right **a**\nleft",
            "left\n:right b\n",
            "",
            "café **bold**",
        };
        for (final String md : notes) {
            final RichText rich = RichText.lossless(md);
            assertNotNull(md, rich);
            assertEquals(md, rich.toMarkdown());
        }
    }

    @Test
    public void unsupportedSyntaxStaysMarkdown() {
        assertNull(RichText.lossless("a `code` b"));
        assertNull(RichText.lossless("[site](http://example.com)"));
        assertNull(RichText.lossless("```\nx\n```"));
        assertNull(RichText.lossless(":right "));
    }

    @Test
    public void legacyMarksBecomeStyles() {
        final RichText rich = RichText.lossless("a **b**");
        assertEquals("a b", rich.text());
        assertEquals(0, rich.style(0));
        assertEquals(RichText.BOLD, rich.style(2));
    }

    @Test
    public void toggleAcrossLinesSkipsNewlines() {
        final RichText rich = RichText.plain("a\nb");
        rich.toggle(0, 3, RichText.BOLD);
        assertEquals("a\nb", rich.text());
        assertEquals("**a**\n**b**", rich.toMarkdown());
        rich.toggle(0, 3, RichText.BOLD);
        assertEquals("a\nb", rich.toMarkdown());
    }

    @Test
    public void nestedStylesNeedNoExtraMarkers() {
        final RichText rich = RichText.plain("abc");
        rich.toggle(0, 3, RichText.BOLD);
        rich.toggle(0, 3, RichText.ITALIC);
        assertEquals("***abc***", rich.toMarkdown());
        rich.toggle(0, 3, RichText.BOLD);
        assertEquals("*abc*", rich.toMarkdown());
    }

    @Test
    public void partialOverlapClosesAndReopens() {
        final RichText rich = RichText.plain("abcd");
        rich.toggle(0, 3, RichText.BOLD);
        rich.toggle(2, 4, RichText.ITALIC);
        assertEquals("**ab*c****d*", rich.toMarkdown());
    }

    @Test
    public void rightAlignIsPerLine() {
        final RichText rich = RichText.plain("a\nb");
        rich.right(2, 3, true);
        assertEquals("a\n:right b", rich.toMarkdown());
        rich.right(2, 3, false);
        assertEquals("a\nb", rich.toMarkdown());
    }

    @Test
    public void insertInheritsGivenStyle() {
        final RichText rich = RichText.plain("ab");
        rich.toggle(0, 2, RichText.BOLD);
        rich.replace(1, 1, "X", RichText.BOLD);
        assertEquals("aXb", rich.text());
        assertEquals("**aXb**", rich.toMarkdown());
        rich.replace(1, 2, "", 0);
        assertEquals("**ab**", rich.toMarkdown());
    }

    @Test
    public void encodeDecodeKeepsTextAndStyles() throws IOException {
        final RichText rich = RichText.lossless("café **bold** ++under++\n:right ~~x~~");
        final RichText back = RichText.decode(rich.encode());
        assertEquals(rich.text(), back.text());
        assertEquals(rich.toMarkdown(), back.toMarkdown());
    }

    @Test
    public void emptyTextEncodes() throws IOException {
        final RichText back = RichText.decode(RichText.plain("").encode());
        assertEquals("", back.text());
    }

    @Test(expected = IOException.class)
    public void unknownVersionIsRejected() throws IOException {
        final byte[] data = RichText.plain("a").encode();
        data[0] = 9;
        RichText.decode(data);
    }
}
