/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.utils;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public final class RichText {

    public static final int BOLD = 1;
    public static final int ITALIC = 2;
    public static final int UNDERLINE = 4;
    public static final int STRIKE = 8;
    public static final int RIGHT = 16;

    public static final int INLINE = BOLD | ITALIC | UNDERLINE | STRIKE;
    private static final int[] ORDER = {BOLD, ITALIC, UNDERLINE, STRIKE};
    private static final int VERSION = 1;

    private String text;
    private byte[] style;

    private RichText(final String text, final byte[] style) {
        this.text = text;
        this.style = style;
    }

    public static RichText plain(final String text) {
        return new RichText(text, new byte[text.length()]);
    }

    public String text() {
        return text;
    }

    public int style(final int at) {
        return style[at];
    }

    public boolean all(final int from, final int to, final int bit) {
        for (int i = from; i < to; i++) {
            if (text.charAt(i) != '\n' && (style[i] & bit) == 0) {
                return false;
            }
        }
        return true;
    }

    public void toggle(final int from, final int to, final int bit) {
        final boolean on = !all(from, to, bit);
        for (int i = from; i < to; i++) {
            if (text.charAt(i) != '\n') {
                style[i] = (byte) (on ? style[i] | bit : style[i] & ~bit);
            }
        }
    }

    public RichText copy() {
        return new RichText(text, style.clone());
    }

    public boolean same(final RichText other) {
        return text.equals(other.text) && Arrays.equals(style, other.style);
    }

    public boolean styled() {
        for (final byte bits : style) {
            if ((bits & INLINE) != 0) {
                return true;
            }
        }
        return false;
    }

    public void right(final int from, final int to, final boolean on) {
        final int last = Math.max(from, to - 1);
        int lo = text.lastIndexOf('\n', from - 1) + 1;
        int hi = text.indexOf('\n', last);
        if (hi < 0) {
            hi = text.length();
        }
        for (int i = lo; i < hi; i++) {
            style[i] = (byte) (on ? style[i] | RIGHT : style[i] & ~RIGHT);
        }
    }

    public void replace(final int from, final int to, final CharSequence ins, final int bits) {
        final String s = ins.toString();
        final StringBuilder sb = new StringBuilder(text.length() - (to - from) + s.length());
        sb.append(text, 0, from).append(s).append(text, to, text.length());
        final byte[] st = new byte[sb.length()];
        System.arraycopy(style, 0, st, 0, from);
        Arrays.fill(st, from, from + s.length(), (byte) bits);
        System.arraycopy(style, to, st, from + s.length(), style.length - to);
        text = sb.toString();
        style = st;
    }

    public String toMarkdown() {
        final StringBuilder sb = new StringBuilder(text.length() + 16);
        int start = 0;
        while (true) {
            int end = text.indexOf('\n', start);
            if (end < 0) {
                end = text.length();
            }
            line(sb, start, end);
            if (end == text.length()) {
                return sb.toString();
            }
            sb.append('\n');
            start = end + 1;
        }
    }

    private void line(final StringBuilder sb, final int from, final int to) {
        if (from < to && (style[from] & RIGHT) != 0) {
            sb.append(MarkdownParser.RIGHT);
        }
        final int[] stack = new int[ORDER.length];
        int depth = 0;
        int opened = 0;
        for (int i = from; i < to; i++) {
            final int want = style[i] & INLINE;
            int k = 0;
            while (k < depth && (want & stack[k]) != 0) {
                k++;
            }
            while (depth > k) {
                depth--;
                opened &= ~stack[depth];
                sb.append(marker(stack[depth]));
            }
            for (final int bit : ORDER) {
                if ((want & bit) != 0 && (opened & bit) == 0) {
                    stack[depth++] = bit;
                    opened |= bit;
                    sb.append(marker(bit));
                }
            }
            sb.append(text.charAt(i));
        }
        while (depth > 0) {
            depth--;
            sb.append(marker(stack[depth]));
        }
    }

    public static RichText lossless(final String md) {
        final RichText rich = fromMarkdown(md);
        return rich != null && rich.toMarkdown().equals(md) ? rich : null;
    }

    private static RichText fromMarkdown(final String md) {
        final StringBuilder sb = new StringBuilder(md.length());
        final ByteArrayOutputStream bits = new ByteArrayOutputStream(md.length());
        final String[] lines = md.split("\n", -1);
        for (int n = 0; n < lines.length; n++) {
            final String line = lines[n];
            final boolean right = line.startsWith(MarkdownParser.RIGHT);
            final String content = right ? line.substring(MarkdownParser.RIGHT.length()) : line;
            if (content.trim().startsWith("```")) {
                return null;
            }
            final int base = right ? RIGHT : 0;
            int at = 0;
            for (final MarkdownParser.Token token : MarkdownParser.tokens(content)) {
                if (token.mark == MarkdownParser.Mark.CODE || token.mark == MarkdownParser.Mark.LINK) {
                    return null;
                }
                append(sb, bits, content, at, token.start, base);
                append(sb, bits, content, token.start + token.open, token.close, base | bit(token.mark));
                at = token.end;
            }
            append(sb, bits, content, at, content.length(), base);
            if (n < lines.length - 1) {
                sb.append('\n');
                bits.write(0);
            }
        }
        final byte[] style = bits.toByteArray();
        return new RichText(sb.toString(), style);
    }

    private static void append(final StringBuilder sb, final ByteArrayOutputStream bits, final String s,
            final int from, final int to, final int flags) {
        sb.append(s, from, to);
        for (int i = from; i < to; i++) {
            bits.write(flags);
        }
    }

    private static int bit(final MarkdownParser.Mark mark) {
        switch (mark) {
            case BOLD:
                return BOLD;
            case ITALIC:
                return ITALIC;
            case UNDERLINE:
                return UNDERLINE;
            default:
                return STRIKE;
        }
    }

    private static String marker(final int bit) {
        switch (bit) {
            case BOLD:
                return "**";
            case ITALIC:
                return "*";
            case UNDERLINE:
                return "++";
            default:
                return "~~";
        }
    }

    public byte[] encode() throws IOException {
        final ByteArrayOutputStream bos = new ByteArrayOutputStream();
        final DataOutputStream out = new DataOutputStream(bos);
        final byte[] utf = text.getBytes(StandardCharsets.UTF_8);
        int runs = 0;
        for (int i = 0; i < style.length; i++) {
            if (i == 0 || style[i] != style[i - 1]) {
                runs++;
            }
        }
        out.writeByte(VERSION);
        out.writeInt(utf.length);
        out.write(utf);
        out.writeInt(runs);
        for (int i = 0; i < style.length;) {
            int j = i;
            while (j < style.length && style[j] == style[i]) {
                j++;
            }
            out.writeByte(style[i]);
            out.writeInt(j - i);
            i = j;
        }
        out.flush();
        return bos.toByteArray();
    }

    public static RichText decode(final byte[] data) throws IOException {
        final DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
        if (in.readUnsignedByte() != VERSION) {
            throw new IOException("rich text version");
        }
        final byte[] utf = new byte[in.readInt()];
        in.readFully(utf);
        final String text = new String(utf, StandardCharsets.UTF_8);
        final byte[] style = new byte[text.length()];
        final int runs = in.readInt();
        int at = 0;
        for (int r = 0; r < runs; r++) {
            final byte bits = in.readByte();
            final int len = in.readInt();
            if (len <= 0 || len > style.length - at) {
                throw new IOException("rich text runs");
            }
            Arrays.fill(style, at, at + len, bits);
            at += len;
        }
        if (at != style.length) {
            throw new IOException("rich text runs");
        }
        return new RichText(text, style);
    }
}
