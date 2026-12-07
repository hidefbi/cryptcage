/*
 * Copyright (C) Ludovico de Nittis
 * Modified by hidefbi, 2026. The changes are listed in NOTICE.md.
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.app;

import android.app.Activity;
import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.preference.PreferenceManager;

import com.cryptcage.utils.VaultException;
import com.cryptcage.utils.VaultSession;
import com.cryptcage.R;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class App extends Application {

    private static Session session;
    private static int aliveActivities;
    private static final List<Runnable> beforeLock = new ArrayList<>();

    public static final class Session {
        public final File file;
        public final VaultSession vault;

        public Session(final File file, final VaultSession vault) {
            this.file = file;
            this.vault = vault;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        removeLeftoverPlainCopies();
        // Light or dark follows the system. The colour palette has its own night colours.
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(final Activity activity, final Bundle savedInstanceState) {
                synchronized (App.class) {
                    aliveActivities++;
                }
            }

            @Override
            public void onActivityStarted(final Activity activity) {
            }

            @Override
            public void onActivityStopped(final Activity activity) {
            }

            @Override
            public void onActivityDestroyed(final Activity activity) {
                boolean last;
                synchronized (App.class) {
                    aliveActivities--;
                    last = aliveActivities <= 0;
                }
                if (last && !activity.isChangingConfigurations()) {
                    lock();
                }
            }

            @Override
            public void onActivityResumed(final Activity activity) {
            }

            @Override
            public void onActivityPaused(final Activity activity) {
            }

            @Override
            public void onActivitySaveInstanceState(final Activity activity, final Bundle outState) {
            }
        });

        registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(final Context context, final Intent intent) {
                lock();
            }
        }, new IntentFilter(Intent.ACTION_SCREEN_OFF));
    }

    public static boolean allowsScreenshots(final Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean("pref_screenshot", false);
    }

    public static String palette(final Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context).getString("pref_palette", "olive");
    }

    public static synchronized Session session() {
        return session;
    }

    public static synchronized boolean isUnlocked() {
        return session != null;
    }

    public static void setSession(final Session next) {
        final Session previous;
        synchronized (App.class) {
            previous = session;
            session = next;
        }
        if (previous != null && previous.vault != next.vault) {
            Tasks.io(previous.vault::close);
        }
    }

    public static void addBeforeLock(final Runnable step) {
        synchronized (App.class) {
            if (!beforeLock.contains(step)) {
                beforeLock.add(step);
            }
        }
    }

    public static void removeBeforeLock(final Runnable step) {
        synchronized (App.class) {
            beforeLock.remove(step);
        }
    }

    public static void lock() {
        final Session closing;
        final List<Runnable> steps;
        synchronized (App.class) {
            closing = session;
            steps = new ArrayList<>(beforeLock);
        }
        if (closing == null) {
            return;
        }
        for (final Runnable step : steps) {
            try {
                step.run();
            } catch (RuntimeException ignored) {
                // a step that fails must not stop the lock
            }
        }
        synchronized (App.class) {
            session = null;
        }
        Tasks.io(() -> {
            try {
                closing.vault.save();
            } catch (VaultException ignored) {
                // the previous good state is still on disk; nothing else to do here
            } finally {
                closing.vault.close();
            }
        });
    }

    public static void persist(final Context context) {
        final Context app = context.getApplicationContext();
        Tasks.io(() -> {
            final Session current = session();
            if (current == null) {
                return;
            }
            try {
                current.vault.save();
            } catch (VaultException e) {
                Tasks.ui(() -> Toast.makeText(app, R.string.toast_saveFailed, Toast.LENGTH_LONG).show());
                return;
            }
            // The save has succeeded. A failed rewrite leaves the saved file in place, so it is
            // simply tried again after a later save.
            try {
                if (current.vault.needsCompaction()) {
                    current.vault.compact();
                }
            } catch (VaultException ignored) {
                // nothing to report: the data is saved and the old file is still valid
            }
        });
    }

    private void removeLeftoverPlainCopies() {
        final File[] files = getCacheDir().listFiles();
        if (files == null) {
            return;
        }
        for (final File file : files) {
            final String name = file.getName();
            if (name.startsWith("view-") || name.startsWith("export-")) {
                file.delete();
            }
        }
    }
}
