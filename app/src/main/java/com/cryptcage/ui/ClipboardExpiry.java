/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.ui;

final class ClipboardExpiry {

    private ClipboardExpiry() {
    }

    static boolean isDue(final String storedUid, final String uid, final long expiresAt, final long now) {
        return uid != null && uid.equals(storedUid) && expiresAt > 0 && now >= expiresAt;
    }
}
