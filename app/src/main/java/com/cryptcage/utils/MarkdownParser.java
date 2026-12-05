/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.utils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the small part of Markdown that the note preview shows: headings, bold, italic, inline
 * code, code blocks, lists, quotes and dividers. Links keep their text and lose the address.
 * Anything else is kept as typed. Bold and italic do not nest. A line break is a line break.
 * There are no Android classes here, so the parser runs in plain unit tests.
 */
public final class MarkdownParser {

    public enum Kind {
        PARAGRAPH, HEADING, QUOTE, BULLET, NUMBERED, CODE, RULE
    }

    /** A piece of text and the styles that apply to it. */
    public static final class Run {
        public final String text;
        public final boolean bold;
        public final boolean italic;
        public final boolean code;

        Run(final String text, final boolean bold, final boolean italic, final boolean code) {
            this.text = text;
            this.bold = bold;
            this.italic = italic;
            this.code = code;
        }
    }

    /** One paragraph, heading, list item, quote, code block or divider. */
    public static final class Block {
        public final Kind kind;
        /** The heading level, or the number of a numbered item. Zero for the other kinds. */
        public final int level;
        public final List<Run> runs;

        Block(final Kind kind, final int level, final List<Run> runs) {
            this.kind = kind;
            this.level = level;
            this.runs = runs;
        }
    }

    private static final Pattern NUMBERED = Pattern.compile("^(\\d{1,9})\\. (.*)$");
    private static final Pattern RULE = Pattern.compile("^ {0,3}([-*_])( *\\1){2,} *$");

    private MarkdownParser() {
    }

    public static List<Block> parse(final CharSequence source) {
        final List<Block> blocks = new ArrayList<>();
        final List<String> code = new ArrayList<>();
        boolean inCode = false;
        for (final String line : source.toString().split("\n", -1)) {
            final String text = line.endsWith("\r") ? line.substring(0, line.length() - 1) : line;
            if (text.trim().startsWith("```")) {
                if (inCode) {
                    blocks.add(codeBlock(code));
                    code.clear();
                }
                inCode = !inCode;
                continue;
            }
            if (inCode) {
                code.add(text);
                continue;
            }
            final Block block = block(text);
            if (block != null) {
                blocks.add(block);
            }
        }
        if (inCode) {
            blocks.add(codeBlock(code));
        }
        return blocks;
    }

    private static Block codeBlock(final List<String> lines) {
        final List<Run> runs = Collections.singletonList(
                new Run(String.join("\n", lines), false, false, true));
        return new Block(Kind.CODE, 0, runs);
    }

    private static Block block(final String text) {
        if (text.trim().isEmpty()) {
            return null;
        }
        if (RULE.matcher(text).matches()) {
            return new Block(Kind.RULE, 0, Collections.<Run>emptyList());
        }
        int hashes = 0;
        while (hashes < text.length() && text.charAt(hashes) == '#') {
            hashes++;
        }
        if (hashes >= 1 && hashes <= 6 && text.length() > hashes && text.charAt(hashes) == ' ') {
            return new Block(Kind.HEADING, hashes, inline(text.substring(hashes + 1)));
        }
        if (text.startsWith("> ")) {
            return new Block(Kind.QUOTE, 0, inline(text.substring(2)));
        }
        if (text.startsWith("- ") || text.startsWith("* ")) {
            return new Block(Kind.BULLET, 0, inline(text.substring(2)));
        }
        final Matcher number = NUMBERED.matcher(text);
        if (number.matches()) {
            return new Block(Kind.NUMBERED, Integer.parseInt(number.group(1)), inline(number.group(2)));
        }
        return new Block(Kind.PARAGRAPH, 0, inline(text));
    }

    /** Splits one line into runs. A marker with no closing partner stays as typed. */
    static List<Run> inline(final String text) {
        final List<Run> runs = new ArrayList<>();
        final StringBuilder plain = new StringBuilder();
        final int n = text.length();
        int i = 0;
        while (i < n) {
            final char c = text.charAt(i);
            int next = -1;
            if (c == '`') {
                final int close = text.indexOf('`', i + 1);
                if (close > i + 1) {
                    flush(runs, plain);
                    runs.add(new Run(text.substring(i + 1, close), false, false, true));
                    next = close + 1;
                }
            } else if (c == '*' && text.startsWith("**", i)) {
                final int close = text.indexOf("**", i + 2);
                if (close > i + 2 && tight(text, i + 2, close)) {
                    flush(runs, plain);
                    runs.add(new Run(text.substring(i + 2, close), true, false, false));
                    next = close + 2;
                }
            } else if (c == '*') {
                final int close = text.indexOf('*', i + 1);
                if (close > i + 1 && tight(text, i + 1, close)) {
                    flush(runs, plain);
                    runs.add(new Run(text.substring(i + 1, close), false, true, false));
                    next = close + 1;
                }
            } else if (c == '[') {
                final int close = text.indexOf(']', i + 1);
                if (close > i + 1 && close + 1 < n && text.charAt(close + 1) == '(') {
                    final int paren = text.indexOf(')', close + 2);
                    if (paren > 0) {
                        plain.append(text, i + 1, close);
                        next = paren + 1;
                    }
                }
            }
            if (next < 0) {
                plain.append(c);
                i++;
            } else {
                i = next;
            }
        }
        flush(runs, plain);
        return runs;
    }

    private static void flush(final List<Run> runs, final StringBuilder plain) {
        if (plain.length() > 0) {
            runs.add(new Run(plain.toString(), false, false, false));
            plain.setLength(0);
        }
    }

    /** True when the text between the markers does not start or end with a space. */
    private static boolean tight(final String text, final int from, final int to) {
        return to > from
                && !Character.isWhitespace(text.charAt(from))
                && !Character.isWhitespace(text.charAt(to - 1));
    }
}
