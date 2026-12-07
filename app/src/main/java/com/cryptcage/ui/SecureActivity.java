/*
 * Copyright (C) Ludovico de Nittis
 * Modified by hidefbi, 2026. The changes are listed in NOTICE.md.
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.ColorUtils;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.cryptcage.app.App;
import com.cryptcage.R;

public abstract class SecureActivity extends AppCompatActivity {

    public static final String EXTRA_NOTE_ID = "note_id";

    private String paletteAtCreate;

    private View statusScrim;

    protected boolean needsVault() {
        return true;
    }

    @Override
    protected void onCreate(final Bundle savedInstanceState) {
        applyScreenshotPolicy(this);
        ClipboardTimer.install(this);
        paletteAtCreate = App.palette(this);
        final int style = paletteStyle(paletteAtCreate);
        if (style != 0) {
            getTheme().applyStyle(style, true);
        }
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().getDecorView().setBackgroundColor(themeBackground());
        applySystemBars();
    }

    static int paletteStyle(final String palette) {
        if ("olive".equals(palette)) {
            return R.style.PaletteOlive;
        }
        if ("sand".equals(palette)) {
            return R.style.PaletteSand;
        }
        return 0;
    }

    static void applyScreenshotPolicy(final Activity activity) {
        final Window window = activity.getWindow();
        if (App.allowsScreenshots(activity)) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

    protected boolean statusBarFollowsBackground() {
        return false;
    }

    protected View headerUnderStatusBar() {
        return null;
    }

    protected int statusBarColor() {
        return statusBarFollowsBackground()
                ? themeBackground()
                : themeColor(com.google.android.material.R.attr.colorSurface);
    }

    private void applySystemBars() {
        final Window window = getWindow();
        final int color = statusBarColor();
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            setWindowStatusBarColor(window, color);
        }
        new WindowInsetsControllerCompat(window, window.getDecorView())
                .setAppearanceLightStatusBars(ColorUtils.calculateLuminance(color) > 0.5);
    }

    @SuppressWarnings("deprecation")
    private static void setWindowStatusBarColor(final Window window, final int color) {
        window.setStatusBarColor(color);
    }

    @Override
    protected void onPause() {
        ClipboardTimer.setForeground(false);
        IdleLock.pause(this);
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (statusScrim != null) {
            statusScrim.requestLayout();
        }
        applyScreenshotPolicy(this);
        ClipboardTimer.setForeground(true);
        IdleLock.resume(this);
        ClipboardTimer.clearIfExpired(this);
        // The colour palette may have been changed on another screen while this one was in the back.
        if (!paletteAtCreate.equals(App.palette(this))) {
            recreate();
        }
    }

    @Override
    public void onContentChanged() {
        super.onContentChanged();
        final View content = findViewById(android.R.id.content);
        if (content == null) {
            return;
        }
        // The status bar area shows this colour. Screens with a toolbar use the surface colour, which
        // is the toolbar's colour, so the two look like one piece.
        content.setBackgroundColor(statusBarColor());
        if (content instanceof ViewGroup && ((ViewGroup) content).getChildCount() > 0) {
            final View root = ((ViewGroup) content).getChildAt(0);
            root.setBackgroundColor(themeBackground());
            SystemBars.fit(root, headerUnderStatusBar());
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            paintStatusBarArea();
        }
    }

    private void paintStatusBarArea() {
        final ViewGroup decor = (ViewGroup) getWindow().getDecorView();
        if (statusScrim == null) {
            statusScrim = new View(this);
        }
        statusScrim.setBackgroundColor(statusBarColor());
        if (statusScrim.getParent() != decor) {
            decor.addView(statusScrim, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, statusBarHeight()));
        }
        statusScrim.bringToFront();
    }

    private int themeBackground() {
        return themeColor(android.R.attr.colorBackground);
    }

    private int themeColor(final int attr) {
        final TypedValue value = new TypedValue();
        getTheme().resolveAttribute(attr, value, true);
        return value.data;
    }

    private int statusBarHeight() {
        final int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : 0;
    }

    static Drawable themeDrawable(final Context context, final int attr) {
        final TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(attr, value, true);
        return ContextCompat.getDrawable(context, value.resourceId);
    }

    protected boolean redirectIfLocked() {
        if (needsVault() && !App.isUnlocked()) {
            showDatabasePicker();
            return true;
        }
        return false;
    }

    void showDatabasePicker() {
        final Intent intent = new Intent(this, SelectDatabaseActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    public boolean dispatchTouchEvent(final MotionEvent event) {
        IdleLock.touch(this);
        return super.dispatchTouchEvent(event);
    }

    @Override
    public boolean dispatchKeyEvent(final KeyEvent event) {
        IdleLock.touch(this);
        return super.dispatchKeyEvent(event);
    }
}
