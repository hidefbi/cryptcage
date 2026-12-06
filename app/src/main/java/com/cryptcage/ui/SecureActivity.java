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

/**
 * Base for every screen. Blocks screenshots and the recent-apps preview, and returns to the
 * database picker when the vault is locked. The window keeps content clear of the system bars,
 * so no extra inset padding is applied here. The background comes from the theme, so the
 * screen is light or dark as a whole.
 */
public abstract class SecureActivity extends AppCompatActivity {

    /** Extra key for the id of a note. */
    public static final String EXTRA_NOTE_ID = "note_id";

    /** The palette that was applied when this screen was created. */
    private String paletteAtCreate;

    /** Paints the status bar area in {@link #statusBarColor()}. Added once to the decor view. */
    private View statusScrim;

    /** Screens that show note data return true. The database picker returns false. */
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

    /** The style for a palette name, or 0 for the base blue theme. */
    static int paletteStyle(final String palette) {
        if ("olive".equals(palette)) {
            return R.style.PaletteOlive;
        }
        if ("sand".equals(palette)) {
            return R.style.PaletteSand;
        }
        return 0;
    }

    /** Blocks screenshots and the recent-apps preview unless the screenshot mode is on. */
    static void applyScreenshotPolicy(final Activity activity) {
        final Window window = activity.getWindow();
        if (App.allowsScreenshots(activity)) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

    /**
     * Screens without a toolbar at the top return true, so the status bar area takes the background
     * colour. Screens with a toolbar keep the default, which is the surface colour.
     */
    protected boolean statusBarFollowsBackground() {
        return false;
    }

    /**
     * A header that should reach up under the status bar, or null. Its top padding is set to the
     * status bar height, so its colour fills that area and the icons sit on it.
     */
    protected View headerUnderStatusBar() {
        return null;
    }

    /**
     * The colour of the status bar area. It is the top colour of the screen, so the bar and the
     * screen below it look like one piece. Screens with a coloured header override this.
     */
    protected int statusBarColor() {
        return statusBarFollowsBackground()
                ? themeBackground()
                : themeColor(com.google.android.material.R.attr.colorSurface);
    }

    /**
     * Sets the status bar colour before Android 15, where the window colour still works. From
     * Android 15 on the colour is painted by {@link #paintStatusBarArea()} instead. The status
     * icons are dark on a light colour and light on a dark one.
     */
    private void applySystemBars() {
        final Window window = getWindow();
        final int color = statusBarColor();
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            setWindowStatusBarColor(window, color);
        }
        new WindowInsetsControllerCompat(window, window.getDecorView())
                .setAppearanceLightStatusBars(ColorUtils.calculateLuminance(color) > 0.5);
    }

    /** Deprecated from Android 15, where it is ignored. Only called before that. */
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

    /**
     * Paints the status bar area on the window's decor view, not inside the content. The decor view
     * starts at the top of the screen, so the strip is exactly the status bar, whatever padding the
     * content has. It is added last, so it draws over the content.
     */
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

    /** The height of the system status bar in pixels, used until the window insets arrive. */
    private int statusBarHeight() {
        final int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : 0;
    }

    /** The drawable that a theme attribute points to, such as a toolbar icon. */
    static Drawable themeDrawable(final Context context, final int attr) {
        final TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(attr, value, true);
        return ContextCompat.getDrawable(context, value.resourceId);
    }

    /** Returns true if this screen was replaced by the database picker. */
    protected boolean redirectIfLocked() {
        if (needsVault() && !App.isUnlocked()) {
            showDatabasePicker();
            return true;
        }
        return false;
    }

    /** Replaces this screen with the database picker. */
    void showDatabasePicker() {
        final Intent intent = new Intent(this, SelectDatabaseActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    /** Every touch and key press restarts the idle lock timer. */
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
