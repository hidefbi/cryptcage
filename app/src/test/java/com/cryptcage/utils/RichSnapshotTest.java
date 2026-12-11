/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;

import org.junit.Test;

public class RichSnapshotTest {

    @Test
    public void styleOnlyChangeIsAnUndoStep() {
        final TextHistory history = new TextHistory("ab");
        final RichText plain = RichText.plain("ab");
        history.edited("ab", 0, 2, 0L, plain);
        final RichText bold = plain.copy();
        bold.toggle(0, 2, RichText.BOLD);
        history.edited("ab", 0, 2, 10L, bold);
        assertTrue(history.canUndo());
        final TextHistory.State back = history.undo();
        assertEquals(0, back.rich.style(0));
    }

    @Test
    public void undoRestoresStylesAndText() {
        final RichText model = RichText.plain("abc");
        final TextHistory history = new TextHistory("");
        history.reset("abc", 3, 3, model.copy());
        model.toggle(0, 3, RichText.ITALIC);
        history.edited("abc", 3, 3, 0L, model.copy());
        final TextHistory.State state = history.undo();
        assertEquals("abc", state.text);
        assertEquals(0, state.rich.style(1));
        assertEquals(RichText.ITALIC, model.style(1));
    }

    @Test
    public void sameStylesAndTextAreNotASecondStep() {
        final TextHistory history = new TextHistory("");
        history.reset("ab", 2, 2, RichText.plain("ab"));
        history.edited("ab", 2, 2, 0L, RichText.plain("ab"));
        assertFalse(history.canUndo());
    }

    @Test
    public void draftKeepsStyles() throws IOException {
        final RichText model = RichText.plain("ab\ncd");
        model.toggle(0, 2, RichText.BOLD);
        model.toggle(3, 5, RichText.STRIKE);
        final Draft draft = new Draft(4, "t", "", model.text(), model.encode());
        final Draft back = Draft.decode(draft.encode());
        assertEquals("ab\ncd", back.body);
        assertEquals(model.toMarkdown(), back.model().toMarkdown());
    }

    @Test
    public void plainDraftHasNoModel() throws IOException {
        final Draft back = Draft.decode(new Draft(-1, "", "", "text").encode());
        assertNull(back.model());
        assertNull(back.rich);
    }

    @Test
    public void styledReportsInlineStylesOnly() {
        final RichText model = RichText.plain("ab");
        assertFalse(model.styled());
        model.right(0, 2, true);
        assertFalse(model.styled());
        model.toggle(0, 1, RichText.UNDERLINE);
        assertTrue(model.styled());
    }

    @Test
    public void sameComparesTextAndStyles() {
        final RichText a = RichText.plain("ab");
        final RichText b = RichText.plain("ab");
        assertTrue(a.same(b));
        b.toggle(0, 1, RichText.BOLD);
        assertFalse(a.same(b));
        assertEquals(0, a.style(0));
    }
}
