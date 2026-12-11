/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.utils;

import com.cryptcage.utils.MarkdownParser.Mark;
import com.cryptcage.utils.MarkdownParser.Token;

import java.util.ArrayList;
import java.util.List;

public final class MarkupEdit {

    public static final class Edit {
        public final int at;
        public final int remove;
        public final String insert;

        Edit(final int at, final int remove, final String insert) {
            this.at = at;
            this.remove = remove;
            this.insert = insert;
        }
    }

    public static final class Plan {
        public final List<Edit> edits;
        public final int selFrom;
        public final int selTo;

        Plan(final List<Edit> edits, final int selFrom, final int selTo) {
            this.edits = edits;
            this.selFrom = selFrom;
            this.selTo = selTo;
        }
    }

    private MarkupEdit() {
    }

    public static Plan plan(final String text, final int lo, final int hi, final Mark mark) {
        final StringBuilder work = new StringBuilder(text);
        final List<Edit> edits = new ArrayList<>();
        final String marker = mark.marker;
        final int n = marker.length();
        if (lo == hi && lo >= n && lo + n <= work.length()
                && work.substring(lo - n, lo).equals(marker) && work.substring(lo, lo + n).equals(marker)) {
            apply(work, edits, lo - n, n, "");
            apply(work, edits, lo - n, n, "");
            return new Plan(edits, lo - n, lo - n);
        }
        final List<int[]> parts = segments(text, lo, hi);
        boolean remove = true;
        for (final int[] part : parts) {
            if (part[0] == part[1] && parts.size() > 1) {
                continue;
            }
            if (covering(work, part[0], part[1], mark) == null) {
                remove = false;
            }
        }
        int shift = 0;
        int[] head = null;
        int[] tail = null;
        int[] last = null;
        for (final int[] part : parts) {
            if (part[0] == part[1] && parts.size() > 1) {
                continue;
            }
            last = part;
            final int from = part[0] + shift;
            final int to = part[1] + shift;
            if (!remove && covering(work, from, to, mark) != null) {
                tail = null;
            } else {
                final int before = work.length();
                final int[] moved = remove
                        ? unwrap(work, edits, from, to, mark)
                        : wrap(work, edits, from, to, marker);
                shift += work.length() - before;
                if (part == parts.get(0)) {
                    head = moved;
                }
                tail = moved;
            }
        }
        if (last == null) {
            return new Plan(edits, lo, hi);
        }
        final int selFrom = head != null ? head[0] : lo;
        final int selTo = tail != null ? tail[1] : last[1] + shift;
        return new Plan(edits, selFrom, selTo);
    }

    private static int[] wrap(final StringBuilder work, final List<Edit> edits, final int from, final int to,
            final String marker) {
        apply(work, edits, to, 0, marker);
        apply(work, edits, from, 0, marker);
        return new int[] {from + marker.length(), to + marker.length()};
    }

    private static int[] unwrap(final StringBuilder work, final List<Edit> edits, final int from, final int to,
            final Mark mark) {
        final int[] tok = covering(work, from, to, mark);
        apply(work, edits, tok[1], tok[3], "");
        apply(work, edits, tok[0], tok[3], "");
        return new int[] {from - removed(from, tok), to - removed(to, tok)};
    }

    private static int removed(final int pos, final int[] tok) {
        return (pos >= tok[0] + tok[3] ? tok[3] : 0) + (pos >= tok[1] + tok[3] ? tok[3] : 0);
    }

    private static void apply(final StringBuilder work, final List<Edit> edits, final int at, final int remove,
            final String insert) {
        work.replace(at, at + remove, insert);
        edits.add(new Edit(at, remove, insert));
    }

    private static int[] covering(final StringBuilder work, final int from, final int to, final Mark mark) {
        final int ls = lineStart(work, from);
        final String line = work.substring(ls, lineEnd(work, from));
        for (final Token t : MarkdownParser.tokens(line)) {
            if (t.mark != mark) {
                continue;
            }
            final int s = ls + t.start;
            final int c = ls + t.close;
            final int e = ls + t.end;
            final int o = t.open;
            if (from == to) {
                if (from >= s + o && from <= c) {
                    return new int[] {s, c, e, o};
                }
            } else if (s <= from && to <= e) {
                return new int[] {s, c, e, o};
            }
        }
        return null;
    }

    private static List<int[]> segments(final String text, final int lo, final int hi) {
        final List<int[]> parts = new ArrayList<>();
        int from = lo;
        while (true) {
            final int nl = text.indexOf('\n', from);
            final int to = nl < 0 || nl > hi ? hi : nl;
            parts.add(new int[] {from, to});
            if (to == hi) {
                break;
            }
            from = to + 1;
        }
        return parts;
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
