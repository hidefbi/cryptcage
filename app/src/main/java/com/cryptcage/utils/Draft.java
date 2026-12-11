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

public final class Draft {

    private static final int VERSION = 1;
    private static final int VERSION_RICH = 2;

    public final long noteId;
    public final String title;
    public final String tags;
    public final String body;
    public final byte[] rich;

    public Draft(final long noteId, final String title, final String tags, final String body) {
        this(noteId, title, tags, body, null);
    }

    public Draft(final long noteId, final String title, final String tags, final String body, final byte[] rich) {
        this.noteId = noteId;
        this.title = title;
        this.tags = tags;
        this.body = body;
        this.rich = rich;
    }

    public RichText model() {
        if (rich == null) {
            return null;
        }
        try {
            return RichText.decode(rich);
        } catch (IOException e) {
            return null;
        }
    }

    public byte[] encode() throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeByte(rich == null ? VERSION : VERSION_RICH);
            out.writeLong(noteId);
            writeText(out, title);
            writeText(out, tags);
            writeText(out, body);
            if (rich != null) {
                out.writeInt(rich.length);
                out.write(rich);
            }
        }
        return bytes.toByteArray();
    }

    public static Draft decode(final byte[] data) throws IOException {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            final int version = in.readUnsignedByte();
            if (version != VERSION && version != VERSION_RICH) {
                throw new IOException("draft version");
            }
            final long id = in.readLong();
            final String title = readText(in);
            final String tags = readText(in);
            final String body = readText(in);
            byte[] rich = null;
            if (version == VERSION_RICH) {
                final int length = in.readInt();
                if (length < 0 || length > in.available()) {
                    throw new IOException("draft length");
                }
                rich = new byte[length];
                in.readFully(rich);
            }
            return new Draft(id, title, tags, body, rich);
        }
    }

    private static void writeText(final DataOutputStream out, final String text) throws IOException {
        final byte[] utf8 = text.getBytes(StandardCharsets.UTF_8);
        out.writeInt(utf8.length);
        out.write(utf8);
    }

    private static String readText(final DataInputStream in) throws IOException {
        final int length = in.readInt();
        if (length < 0 || length > in.available()) {
            throw new IOException("draft length");
        }
        final byte[] utf8 = new byte[length];
        in.readFully(utf8);
        return new String(utf8, StandardCharsets.UTF_8);
    }
}
