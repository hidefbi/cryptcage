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

/**
 * Keeps a screen's content clear of the status bar, the navigation bar and the keyboard. The
 * window is drawn edge to edge, so the space for those bars is added as padding on the root view.
 * The root must not have padding of its own, because this replaces it.
 */
final class SystemBars {

    private SystemBars() {
    }

    static void fit(final View root) {
        fit(root, null);
    }

    /**
     * As {@link #fit(View)}, and the status bar scrim, if given, is made as tall as the status bar
     * so that it covers that area with its own colour.
     */
    static void fit(final View root, final View statusScrim) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            final Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            final int keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            view.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, keyboard));
            if (statusScrim != null && statusScrim.getLayoutParams().height != bars.top) {
                statusScrim.getLayoutParams().height = bars.top;
                statusScrim.requestLayout();
            }
            return WindowInsetsCompat.CONSUMED;
        });
    }
}
