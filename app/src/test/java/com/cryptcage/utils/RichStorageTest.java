/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class RichStorageTest {

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    private File newFile() {
        return new File(folder.getRoot(), "vault.cc3");
    }

    private static char[] password() {
        return "correct horse battery".toCharArray();
    }

    private static int version(final File file) throws Exception {
        return Files.readAllBytes(file.toPath())[4];
    }

    private static RichText styled() {
        final RichText rich = RichText.plain("abc\ndef");
        rich.toggle(0, 3, RichText.BOLD);
        rich.toggle(0, 3, RichText.ITALIC);
        rich.toggle(4, 7, RichText.STRIKE);
        return rich;
    }

    @Test
    public void legacyNoteStaysMarkdownUntilRichSave() throws Exception {
        final File file = newFile();
        final long id;
        try (VaultSession session = VaultSession.create(file, password())) {
            id = session.addNote("t", "**a** plain", "");
            session.save();
        }
        assertEquals(3, version(file));
        try (VaultSession session = VaultSession.open(file, password())) {
            assertEquals("a plain", session.richBody(id).text());
            session.updateRich(id, "t", RichText.lossless("**a** plain"), "");
            session.save();
        }
        assertEquals(4, version(file));
        try (VaultSession session = VaultSession.open(file, password())) {
            assertEquals("**a** plain", session.body(id));
        }
    }

    @Test
    public void unsupportedLegacyNoteIsNotConverted() throws Exception {
        final File file = newFile();
        final long id;
        try (VaultSession session = VaultSession.create(file, password())) {
            id = session.addNote("t", "a `code` b", "");
            session.save();
        }
        try (VaultSession session = VaultSession.open(file, password())) {
            assertNull(session.richBody(id));
            assertEquals("a `code` b", session.body(id));
        }
        assertEquals(3, version(file));
    }

    @Test
    public void richNoteSurvivesReopen() throws Exception {
        final File file = newFile();
        final long id;
        try (VaultSession session = VaultSession.create(file, password())) {
            id = session.addRich("t", styled(), "");
            session.save();
        }
        assertEquals(4, version(file));
        try (VaultSession session = VaultSession.open(file, password())) {
            assertEquals(styled().toMarkdown(), session.body(id));
            assertEquals("abc\ndef", session.richBody(id).text());
        }
    }

    @Test
    public void unknownVersionIsRejected() throws Exception {
        final File file = newFile();
        try (VaultSession session = VaultSession.create(file, password())) {
            session.addRich("t", styled(), "");
            session.save();
        }
        final byte[] bytes = Files.readAllBytes(file.toPath());
        bytes[4] = 5;
        Files.write(file.toPath(), bytes);
        try {
            VaultSession.open(file, password());
            fail();
        } catch (VaultException e) {
            assertEquals(VaultException.Reason.NOT_A_VAULT, e.getReason());
        }
    }

    @Test
    public void rekeyAndCompactKeepRichNotes() throws Exception {
        final File file = newFile();
        final long id;
        try (VaultSession session = VaultSession.create(file, password())) {
            id = session.addRich("t", styled(), "");
            session.save();
        }
        final char[] next = "another passphrase here".toCharArray();
        try (VaultSession session = VaultSession.open(file, password())) {
            session.changePassword(next);
            session.compact();
        }
        assertEquals(4, version(file));
        try (VaultSession session = VaultSession.open(file, next)) {
            assertEquals(styled().toMarkdown(), session.body(id));
        }
    }

    @Test
    public void duplicateKeepsRichStyles() throws Exception {
        final File file = newFile();
        try (VaultSession session = VaultSession.create(file, password())) {
            final long id = session.addRich("t", styled(), "");
            final long copy = session.duplicate(id, "copy");
            session.save();
            assertEquals(session.body(id), session.body(copy));
            assertEquals("abc\ndef", session.richBody(copy).text());
        }
    }
}
