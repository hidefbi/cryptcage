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

import java.util.List;

import org.junit.Test;

import com.cryptcage.utils.MarkdownParser.Block;
import com.cryptcage.utils.MarkdownParser.Kind;
import com.cryptcage.utils.MarkdownParser.Run;

public class MarkdownParserTest {

    @Test
    public void headingKeepsItsLevel() {
        final Block block = only(MarkdownParser.parse("## Notes"));
        assertEquals(Kind.HEADING, block.kind);
        assertEquals(2, block.level);
        assertEquals("Notes", text(block));
    }

    @Test
    public void sevenHashesIsPlainText() {
        final Block block = only(MarkdownParser.parse("####### no"));
        assertEquals(Kind.PARAGRAPH, block.kind);
        assertEquals("####### no", text(block));
    }

    @Test
    public void inlineStylesSplitTheLine() {
        final List<Run> runs = only(MarkdownParser.parse("a **b** *c* `d`")).runs;
        assertEquals(6, runs.size());
        assertRun(runs.get(0), "a ", false, false, false);
        assertRun(runs.get(1), "b", true, false, false);
        assertRun(runs.get(2), " ", false, false, false);
        assertRun(runs.get(3), "c", false, true, false);
        assertRun(runs.get(4), " ", false, false, false);
        assertRun(runs.get(5), "d", false, false, true);
    }

    @Test
    public void underlineAndStrikeRuns() {
        final List<Run> runs = only(MarkdownParser.parse("a ++b++ ~~c~~")).runs;
        assertEquals(4, runs.size());
        assertTrue(runs.get(1).underline);
        assertEquals("b", runs.get(1).text);
        assertTrue(runs.get(3).strike);
        assertEquals("c", runs.get(3).text);
    }

    @Test
    public void plusAndTildeStayAsTyped() {
        assertEquals("C++ and Java", text(only(MarkdownParser.parse("C++ and Java"))));
        assertEquals("~~ x", text(only(MarkdownParser.parse("~~ x"))));
    }

    @Test
    public void rightPrefixSetsAlignment() {
        final Block block = only(MarkdownParser.parse(":right **done**"));
        assertTrue(block.right);
        assertEquals("done", text(block));
        assertFalse(only(MarkdownParser.parse("right")).right);
        assertEquals(0, MarkdownParser.parse(":right   ").size());
    }

    @Test
    public void linkKeepsTextOnly() {
        assertEquals("see site", text(only(MarkdownParser.parse("see [site](https://example.com)"))));
    }

    @Test
    public void unmatchedStarsStayAsTyped() {
        assertEquals("2 * 3 * 4", text(only(MarkdownParser.parse("2 * 3 * 4"))));
        assertEquals("a*b", text(only(MarkdownParser.parse("a*b"))));
    }

    @Test
    public void codeBlockIsNotParsedAgain() {
        final Block block = only(MarkdownParser.parse("```\nx\n*y*\n```"));
        assertEquals(Kind.CODE, block.kind);
        assertEquals(1, block.runs.size());
        assertRun(block.runs.get(0), "x\n*y*", false, false, true);
    }

    @Test
    public void unclosedCodeBlockRunsToTheEnd() {
        final Block block = only(MarkdownParser.parse("```\nabc"));
        assertEquals(Kind.CODE, block.kind);
        assertEquals("abc", text(block));
    }

    @Test
    public void listsQuotesAndDividers() {
        final List<Block> blocks = MarkdownParser.parse("- one\n3. two\n> three\n---");
        assertEquals(4, blocks.size());
        assertEquals(Kind.BULLET, blocks.get(0).kind);
        assertEquals(Kind.NUMBERED, blocks.get(1).kind);
        assertEquals(3, blocks.get(1).level);
        assertEquals(Kind.QUOTE, blocks.get(2).kind);
        assertEquals(Kind.RULE, blocks.get(3).kind);
        assertTrue(blocks.get(3).runs.isEmpty());
    }

    @Test
    public void asteriskRuleIsADivider() {
        assertEquals(Kind.RULE, only(MarkdownParser.parse("* * *")).kind);
    }

    @Test
    public void blankLinesAreSkipped() {
        final List<Block> blocks = MarkdownParser.parse("a\n\n\nb\r\n");
        assertEquals(2, blocks.size());
        assertEquals("a", text(blocks.get(0)));
        assertEquals("b", text(blocks.get(1)));
        assertFalse(blocks.isEmpty());
    }

    private static Block only(final List<Block> blocks) {
        assertEquals(1, blocks.size());
        return blocks.get(0);
    }

    private static String text(final Block block) {
        final StringBuilder out = new StringBuilder();
        for (final Run run : block.runs) {
            out.append(run.text);
        }
        return out.toString();
    }

    private static void assertRun(final Run run, final String text, final boolean bold,
            final boolean italic, final boolean code) {
        assertEquals(text, run.text);
        assertEquals(bold, run.bold);
        assertEquals(italic, run.italic);
        assertEquals(code, run.code);
    }

    @Test
    public void tokensReportMarkerPositions() {
        final List<MarkdownParser.Token> tokens = MarkdownParser.tokens("a **b** *c*");
        assertEquals(2, tokens.size());
        assertEquals(MarkdownParser.Mark.BOLD, tokens.get(0).mark);
        assertEquals(2, tokens.get(0).start);
        assertEquals(5, tokens.get(0).close);
        assertEquals(7, tokens.get(0).end);
        assertEquals(MarkdownParser.Mark.ITALIC, tokens.get(1).mark);
        assertEquals(8, tokens.get(1).start);
        assertEquals(10, tokens.get(1).close);
        assertEquals(11, tokens.get(1).end);
    }
}
