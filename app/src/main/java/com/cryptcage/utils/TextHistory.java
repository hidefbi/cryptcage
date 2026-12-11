/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.utils;

import java.util.ArrayList;
import java.util.List;

public final class TextHistory {

    public static final class State {
        public final String text;
        public final int selectionStart;
        public final int selectionEnd;
        public final RichText rich;

        State(final String text, final int selectionStart, final int selectionEnd, final RichText rich) {
            this.text = text;
            this.selectionStart = selectionStart;
            this.selectionEnd = selectionEnd;
            this.rich = rich;
        }
    }

    static final long GROUP_MILLIS = 1500;
    static final int MAX_STEPS = 200;

    private final List<State> undoSteps = new ArrayList<>();
    private final List<State> redoSteps = new ArrayList<>();
    private State current;
    private long lastEdit;
    private boolean grouping;

    public TextHistory(final String text) {
        this.current = new State(text, text.length(), text.length(), null);
    }

    public void reset(final String text, final int selectionStart, final int selectionEnd) {
        reset(text, selectionStart, selectionEnd, null);
    }

    public void reset(final String text, final int selectionStart, final int selectionEnd, final RichText rich) {
        undoSteps.clear();
        redoSteps.clear();
        current = new State(text, selectionStart, selectionEnd, rich);
        grouping = false;
    }

    public void edited(final String text, final int selectionStart, final int selectionEnd, final long now) {
        edited(text, selectionStart, selectionEnd, now, null);
    }

    public void edited(final String text, final int selectionStart, final int selectionEnd, final long now,
                       final RichText rich) {
        if (text.equals(current.text) && sameRich(rich, current.rich)) {
            current = new State(text, selectionStart, selectionEnd, rich);
            return;
        }
        final boolean single = Math.abs(text.length() - current.text.length()) == 1;
        final boolean joins = grouping && single && now - lastEdit < GROUP_MILLIS;
        if (!joins) {
            undoSteps.add(current);
            if (undoSteps.size() > MAX_STEPS) {
                undoSteps.remove(0);
            }
        }
        grouping = single;
        redoSteps.clear();
        current = new State(text, selectionStart, selectionEnd, rich);
        lastEdit = now;
    }

    public boolean canUndo() {
        return !undoSteps.isEmpty();
    }

    public boolean canRedo() {
        return !redoSteps.isEmpty();
    }

    public State undo() {
        if (undoSteps.isEmpty()) {
            return null;
        }
        redoSteps.add(current);
        current = undoSteps.remove(undoSteps.size() - 1);
        grouping = false;
        return current;
    }

    public State redo() {
        if (redoSteps.isEmpty()) {
            return null;
        }
        undoSteps.add(current);
        current = redoSteps.remove(redoSteps.size() - 1);
        grouping = false;
        return current;
    }

    private static boolean sameRich(final RichText a, final RichText b) {
        return a == null ? b == null : b != null && a.same(b);
    }
}
