/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.ui;

import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

final class SystemBars {

    private SystemBars() {
    }

    static void fit(final View root) {
        fit(root, null);
    }

    static void fit(final View root, final View header) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            // The larger of the system bars and any notch or cutout, on every side.
            final Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            final int keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            final int rootTop = header == null ? bars.top : 0;
            view.setPadding(bars.left, rootTop, bars.right, Math.max(bars.bottom, keyboard));
            if (header != null) {
                header.setPadding(header.getPaddingLeft(), bars.top,
                        header.getPaddingRight(), header.getPaddingBottom());
            }
            return WindowInsetsCompat.CONSUMED;
        });
    }
}
