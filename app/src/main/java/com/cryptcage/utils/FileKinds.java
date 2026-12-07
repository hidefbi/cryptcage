/*
 * Copyright (C) Ludovico de Nittis
 * Modified by hidefbi, 2026. The changes are listed in NOTICE.md.
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.utils;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class FileKinds {

    public static final long MAX_FILE_BYTES = 100L * 1024 * 1024;

    public enum Type {
        OVPN,
        CONF,
        PDF,
        TXT
    }

    private FileKinds() {
    }

    public static Type typeOf(final String fileName) {
        if (fileName == null) {
            return null;
        }
        final int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return null;
        }
        switch (fileName.substring(dot + 1).toLowerCase(Locale.ROOT)) {
            case "ovpn":
                return Type.OVPN;
            case "conf":
                return Type.CONF;
            case "pdf":
                return Type.PDF;
            case "txt":
                return Type.TXT;
            default:
                return null;
        }
    }

    public static boolean isUtf8Text(final byte[] data) {
        for (byte b : data) {
            if (b == 0) {
                return false;
            }
        }
        try {
            StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(data));
            return true;
        } catch (CharacterCodingException e) {
            return false;
        }
    }
}
