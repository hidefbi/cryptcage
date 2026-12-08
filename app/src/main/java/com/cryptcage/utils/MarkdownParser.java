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

public final class MarkdownParser {

    public enum Kind {
        PARAGRAPH, HEADING, QUOTE, BULLET, NUMBERED, CODE, RULE
    }

    public enum Mark {
        BOLD("**"), ITALIC("*"), UNDERLINE("++"), STRIKE("~~"), CODE("`"), LINK("[");

        public final String marker;

        Mark(final String marker) {
            this.marker = marker;
        }
    }

    public static final class Token {
        public final Mark mark;
        public final int start;
        public final int open;
        public final int close;
        public final int end;

        Token(final Mark mark, final int start, final int open, final int close, final int end) {
            this.mark = mark;
            this.start = start;
            this.open = open;
            this.close = close;
            this.end = end;
        }
    }

    public static final class Run {
        public final String text;
        public final boolean bold;
        public final boolean italic;
        public final boolean code;
        public final boolean underline;
        public final boolean strike;

        Run(final String text, final boolean bold, final boolean italic, final boolean code,
                final boolean underline, final boolean strike) {
            this.text = text;
            this.bold = bold;
            this.italic = italic;
            this.code = code;
            this.underline = underline;
            this.strike = strike;
        }
    }

    public static final class Block {
        public final Kind kind;
        public final int level;
        public final List<Run> runs;
        public final boolean right;

        Block(final Kind kind, final int level, final List<Run> runs, final boolean right) {
            this.kind = kind;
            this.level = level;
            this.runs = runs;
            this.right = right;
        }
    }

    public static final String RIGHT = ":right ";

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
                new Run(String.join("\n", lines), false, false, true, false, false));
        return new Block(Kind.CODE, 0, runs, false);
    }

    private static Block block(final String text) {
        if (text.startsWith(RIGHT)) {
            final Block inner = block(text.substring(RIGHT.length()));
            return inner == null ? null : new Block(inner.kind, inner.level, inner.runs, true);
        }
        if (text.trim().isEmpty()) {
            return null;
        }
        if (RULE.matcher(text).matches()) {
            return new Block(Kind.RULE, 0, Collections.<Run>emptyList(), false);
        }
        int hashes = 0;
        while (hashes < text.length() && text.charAt(hashes) == '#') {
            hashes++;
        }
        if (hashes >= 1 && hashes <= 6 && text.length() > hashes && text.charAt(hashes) == ' ') {
            return new Block(Kind.HEADING, hashes, inline(text.substring(hashes + 1)), false);
        }
        if (text.startsWith("> ")) {
            return new Block(Kind.QUOTE, 0, inline(text.substring(2)), false);
        }
        if (text.startsWith("- ") || text.startsWith("* ")) {
            return new Block(Kind.BULLET, 0, inline(text.substring(2)), false);
        }
        final Matcher number = NUMBERED.matcher(text);
        if (number.matches()) {
            return new Block(Kind.NUMBERED, Integer.parseInt(number.group(1)), inline(number.group(2)), false);
        }
        return new Block(Kind.PARAGRAPH, 0, inline(text), false);
    }

    static List<Run> inline(final String text) {
        final List<Run> runs = new ArrayList<>();
        final StringBuilder plain = new StringBuilder();
        int at = 0;
        for (final Token token : tokens(text)) {
            plain.append(text, at, token.start);
            if (token.mark == Mark.LINK) {
                plain.append(text, token.start + 1, token.close);
            } else {
                flush(runs, plain);
                runs.add(run(text.substring(token.start + token.open, token.close), token.mark));
            }
            at = token.end;
        }
        plain.append(text, at, text.length());
        flush(runs, plain);
        return runs;
    }

    public static List<Token> tokens(final String text) {
        final List<Token> tokens = new ArrayList<>();
        int i = 0;
        while (i < text.length()) {
            final Token token = token(text, i);
            if (token == null) {
                i++;
            } else {
                tokens.add(token);
                i = token.end;
            }
        }
        return tokens;
    }

    private static Token token(final String text, final int i) {
        final char c = text.charAt(i);
        if (c == '`') {
            final int close = text.indexOf('`', i + 1);
            return close > i + 1 ? new Token(Mark.CODE, i, 1, close, close + 1) : null;
        }
        if (c == '[') {
            final int close = text.indexOf(']', i + 1);
            if (close > i + 1 && close + 1 < text.length() && text.charAt(close + 1) == '(') {
                final int paren = text.indexOf(')', close + 2);
                if (paren > 0) {
                    return new Token(Mark.LINK, i, 1, close, paren + 1);
                }
            }
            return null;
        }
        if (c == '*') {
            return delimited(text, i, text.startsWith("**", i) ? Mark.BOLD : Mark.ITALIC);
        }
        if (c == '+' && text.startsWith("++", i)) {
            return delimited(text, i, Mark.UNDERLINE);
        }
        if (c == '~' && text.startsWith("~~", i)) {
            return delimited(text, i, Mark.STRIKE);
        }
        return null;
    }

    private static Token delimited(final String text, final int i, final Mark mark) {
        final int open = mark.marker.length();
        final int close = text.indexOf(mark.marker, i + open);
        if (close > i + open && tight(text, i + open, close)) {
            return new Token(mark, i, open, close, close + open);
        }
        return null;
    }

    private static Run run(final String text, final Mark mark) {
        return new Run(text, mark == Mark.BOLD, mark == Mark.ITALIC, mark == Mark.CODE,
                mark == Mark.UNDERLINE, mark == Mark.STRIKE);
    }

    private static void flush(final List<Run> runs, final StringBuilder plain) {
        if (plain.length() > 0) {
            runs.add(new Run(plain.toString(), false, false, false, false, false));
            plain.setLength(0);
        }
    }

    private static boolean tight(final String text, final int from, final int to) {
        return to > from
                && !Character.isWhitespace(text.charAt(from))
                && !Character.isWhitespace(text.charAt(to - 1));
    }
}
