/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.utils;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

public final class VaultSession implements AutoCloseable {

    public static final long CONTENT_LIMIT = NoteRepository.CONTENT_LIMIT;

    public static final long MAX_FILE_BYTES = FileKinds.MAX_FILE_BYTES;

    public static final long MAX_NOTE_BYTES = 8L * 1024 * 1024;

    public static final long MAX_CONTAINER_BYTES = 2L * CONTENT_LIMIT;

    public static final class Summary {
        public final long id;
        public final boolean file;
        public final String title;
        public final String tags;
        public final String fileName;
        public final boolean starred;
        public final boolean readOnly;
        public final long order;
        public final long size;

        Summary(final NoteRepository.Entry entry) {
            this.id = entry.id;
            this.file = entry.isFile();
            this.title = entry.title;
            this.tags = entry.tags;
            this.fileName = entry.fileName;
            this.starred = entry.starred;
            this.readOnly = entry.readOnly;
            this.order = entry.order;
            this.size = entry.size;
        }
    }

    private final NoteRepository repo;
    private final GenerationGuard guard;
    private final String path;
    private boolean closed;

    private VaultSession(final NoteRepository repo, final GenerationGuard guard, final String path) {
        this.repo = repo;
        this.guard = guard;
        this.path = path;
    }

    private void remember() {
        if (guard != null) {
            guard.remember(path, repo.generation());
        }
    }

    public static VaultSession create(final File file, final char[] password) throws VaultException {
        return create(file, password, null);
    }

    public static VaultSession create(final File file, final char[] password, final GenerationGuard guard)
            throws VaultException {
        final String path = file.getAbsolutePath();
        try {
            if (guard != null) {
                guard.forget(path);
            }
            final VaultSession session = new VaultSession(
                    NoteRepository.create(file, password, Cryptox.DEFAULT_ITERATIONS), guard, path);
            session.remember();
            return session;
        } catch (StoreException e) {
            throw translate(e);
        }
    }

    public static VaultSession open(final File file, final char[] password) throws VaultException {
        return open(file, password, null);
    }

    public static VaultSession open(final File file, final char[] password, final GenerationGuard guard)
            throws VaultException {
        final String path = file.getAbsolutePath();
        final VaultSession session;
        try {
            session = new VaultSession(NoteRepository.open(file, password), guard, path);
        } catch (StoreException e) {
            throw translate(e);
        }
        if (guard != null) {
            if (session.repo.generation() < guard.seen(path)) {
                session.close();
                throw new VaultException(VaultException.Reason.ROLLED_BACK, null);
            }
            session.remember();
        }
        if (session.repo.iterations() < Cryptox.DEFAULT_ITERATIONS) {
            session.upgradeKdf(password);
        }
        return session;
    }

    private void upgradeKdf(final char[] password) {
        try {
            changePassword(password);
        } catch (VaultException e) {
            // Keep the old key. The next open tries again.
        }
    }

    public static boolean isVault(final File file) {
        try (InputStream in = new FileInputStream(file)) {
            final byte[] head = new byte[4];
            return in.read(head) == head.length && looksLikeVault(head);
        } catch (IOException e) {
            return false;
        }
    }

    public static boolean looksLikeVault(final byte[] head) {
        return head != null && head.length >= 4
                && head[0] == 'C' && head[1] == 'C' && head[2] == '3' && head[3] == 0;
    }

    public synchronized List<Summary> list() {
        final List<Summary> out = new ArrayList<>();
        if (closed) {
            return out;
        }
        for (NoteRepository.Entry entry : repo.list()) {
            out.add(new Summary(entry));
        }
        return out;
    }

    public synchronized Summary summary(final long id) throws VaultException {
        return new Summary(entry(id));
    }

    public synchronized String body(final long id) throws VaultException {
        try {
            return live().readBody(id);
        } catch (StoreException e) {
            throw translate(e);
        }
    }

    public synchronized byte[] fileData(final long id) throws VaultException {
        try {
            return live().readFile(id);
        } catch (StoreException e) {
            throw translate(e);
        }
    }

    public synchronized void copyFile(final long id, final OutputStream out)
            throws VaultException, IOException {
        try {
            live().copyFile(id, out);
        } catch (StoreException e) {
            throw translate(e);
        }
    }

    public synchronized long addNote(final String title, final String body, final String tags)
            throws VaultException {
        checkNoteSize(body);
        try {
            return live().addNote(title, body, tags);
        } catch (StoreException e) {
            throw translate(e);
        }
    }

    public synchronized void updateNote(final long id, final String title, final String body, final String tags)
            throws VaultException {
        checkNoteSize(body);
        try {
            live().updateNote(id, title, body, tags);
        } catch (StoreException e) {
            throw translate(e);
        }
    }

    public synchronized boolean richVault() {
        return !closed && repo.rich();
    }

    public synchronized boolean richStored(final long id) throws VaultException {
        return entry(id).kind == NoteRepository.KIND_NOTE_RICH;
    }

    public synchronized RichText richBody(final long id) throws VaultException {
        try {
            return live().readRich(id);
        } catch (StoreException e) {
            throw translate(e);
        }
    }

    public synchronized long addRich(final String title, final RichText rich, final String tags)
            throws VaultException {
        final byte[] data = encodeRich(rich);
        try {
            return live().addRich(title, data, tags);
        } catch (StoreException e) {
            throw translate(e);
        }
    }

    public synchronized void updateRich(final long id, final String title, final RichText rich, final String tags)
            throws VaultException {
        final byte[] data = encodeRich(rich);
        try {
            live().updateRich(id, title, data, tags);
        } catch (StoreException e) {
            throw translate(e);
        }
        remember();
    }

    public synchronized long addFile(final String name, final byte[] data) throws VaultException {
        checkFileSize(data);
        try {
            return live().addFile(name, data);
        } catch (StoreException e) {
            throw translate(e);
        }
    }

    public synchronized void replaceFile(final long id, final String name, final byte[] data)
            throws VaultException {
        checkFileSize(data);
        try {
            live().replaceFile(id, name, data);
        } catch (StoreException e) {
            throw translate(e);
        }
    }

    public synchronized void setStarred(final long id, final boolean starred) throws VaultException {
        try {
            live().setStarred(id, starred);
        } catch (StoreException e) {
            throw translate(e);
        }
    }

    public synchronized void setReadOnly(final long id, final boolean readOnly) throws VaultException {
        try {
            live().setReadOnly(id, readOnly);
        } catch (StoreException e) {
            throw translate(e);
        }
    }

    public synchronized long duplicate(final long id, final String title) throws VaultException {
        try {
            return live().duplicate(id, title);
        } catch (StoreException e) {
            throw translate(e);
        }
    }

    public synchronized void reorder(final List<Long> ids) throws VaultException {
        try {
            live().reorder(ids);
        } catch (StoreException e) {
            throw translate(e);
        }
    }

    public synchronized void delete(final long id) throws VaultException {
        try {
            live().delete(id);
        } catch (StoreException e) {
            throw translate(e);
        }
    }

    public List<Long> search(final String text) throws VaultException {
        final String needle = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        final List<Long> ids = new ArrayList<>();
        synchronized (this) {
            for (NoteRepository.Entry entry : live().list()) {
                ids.add(entry.id);
            }
        }
        final List<Long> hits = new ArrayList<>();
        for (Long id : ids) {
            synchronized (this) {
                final NoteRepository.Entry entry = live().entry(id);
                if (entry == null) {
                    continue;
                }
                if (needle.isEmpty() || matchesIndex(entry, needle)) {
                    hits.add(id);
                } else if (!entry.isFile() && bodyContains(id, needle)) {
                    hits.add(id);
                }
            }
        }
        return hits;
    }

    public synchronized Map<String, Integer> tagCounts() {
        final Map<String, Integer> counts = new TreeMap<>();
        if (closed) {
            return counts;
        }
        for (NoteRepository.Entry entry : repo.list()) {
            if (entry.isFile()) {
                continue;
            }
            for (String tag : TagText.splitTags(entry.tags)) {
                final String key = tag.toLowerCase(Locale.ROOT);
                final Integer count = counts.get(key);
                counts.put(key, count == null ? 1 : count + 1);
            }
        }
        return counts;
    }

    public synchronized List<Long> withTag(final String tag) {
        final List<Long> ids = new ArrayList<>();
        if (tag == null || closed) {
            return ids;
        }
        final String key = tag.trim().toLowerCase(Locale.ROOT);
        for (NoteRepository.Entry entry : repo.list()) {
            if (entry.isFile()) {
                continue;
            }
            for (String part : TagText.splitTags(entry.tags)) {
                if (part.toLowerCase(Locale.ROOT).equals(key)) {
                    ids.add(entry.id);
                    break;
                }
            }
        }
        return ids;
    }

    public synchronized void save() throws VaultException {
        try {
            live().commit();
        } catch (StoreException e) {
            throw translate(e);
        }
        remember();
    }

    public synchronized void changePassword(final char[] password) throws VaultException {
        try {
            live().changePassword(password);
        } catch (StoreException e) {
            throw translate(e);
        }
        remember();
    }

    public synchronized boolean needsCompaction() throws VaultException {
        try {
            return live().needsCompaction();
        } catch (StoreException e) {
            throw translate(e);
        }
    }

    public synchronized void compact() throws VaultException {
        try {
            live().compact();
        } catch (StoreException e) {
            throw translate(e);
        }
        remember();
    }

    public synchronized long usedBytes() {
        return closed ? 0 : repo.usedBytes();
    }

    @Override
    public synchronized void close() {
        if (!closed) {
            closed = true;
            repo.close();
        }
    }

    private NoteRepository live() throws VaultException {
        if (closed) {
            throw new VaultException(VaultException.Reason.REJECTED, null);
        }
        return repo;
    }

    private NoteRepository.Entry entry(final long id) throws VaultException {
        final NoteRepository.Entry entry = live().entry(id);
        if (entry == null) {
            throw new VaultException(VaultException.Reason.REJECTED, null);
        }
        return entry;
    }

    private boolean bodyContains(final long id, final String needle) throws VaultException {
        try {
            return live().readBody(id).toLowerCase(Locale.ROOT).contains(needle);
        } catch (StoreException e) {
            throw translate(e);
        }
    }

    private static boolean matchesIndex(final NoteRepository.Entry entry, final String needle) {
        return contains(entry.title, needle) || contains(entry.tags, needle) || contains(entry.fileName, needle);
    }

    private static boolean contains(final String value, final String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    public synchronized byte[] sealDraft(final byte[] plain) throws VaultException {
        try {
            return live().sealDraft(plain);
        } catch (StoreException e) {
            throw translate(e);
        }
    }

    public synchronized byte[] openDraft(final byte[] sealed) throws VaultException {
        try {
            return live().openDraft(sealed);
        } catch (StoreException e) {
            throw translate(e);
        }
    }

    private static byte[] encodeRich(final RichText rich) throws VaultException {
        final byte[] data;
        try {
            data = rich.encode();
        } catch (IOException e) {
            throw new VaultException(VaultException.Reason.INTERNAL, e);
        }
        if (data.length > MAX_NOTE_BYTES) {
            throw new VaultException(VaultException.Reason.TOO_LARGE, null);
        }
        return data;
    }

    private static void checkNoteSize(final String body) throws VaultException {
        if (body != null && body.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_NOTE_BYTES) {
            throw new VaultException(VaultException.Reason.TOO_LARGE, null);
        }
    }

    private static void checkFileSize(final byte[] data) throws VaultException {
        if (data != null && data.length > MAX_FILE_BYTES) {
            throw new VaultException(VaultException.Reason.TOO_LARGE, null);
        }
    }

    private static VaultException translate(final StoreException e) {
        switch (e.reason()) {
            case NOT_A_STORE:
                return new VaultException(VaultException.Reason.NOT_A_VAULT, e);
            case AUTH_FAILED:
            case CORRUPT:
                return new VaultException(VaultException.Reason.BAD_PASSWORD_OR_DAMAGED, e);
            case IO:
            case EXISTS:
                return new VaultException(VaultException.Reason.IO, e);
            case LIMIT_REACHED:
                return new VaultException(VaultException.Reason.LIMIT_REACHED, e);
            case BAD_ARGUMENT:
                return new VaultException(VaultException.Reason.REJECTED, e);
            default:
                return new VaultException(VaultException.Reason.INTERNAL, e);
        }
    }
}
