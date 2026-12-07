/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.ui;

import java.util.List;

import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;

final class NoteGestures implements RecyclerView.OnItemTouchListener {

    interface Host {
        boolean menuAllowed();

        boolean dragAllowed();

        void showMenu(long id, View row, float x, float y);

        void dismissMenu();

        void orderChanged(List<Long> ids);
    }

    private enum Phase { IDLE, PRESSED, MENU, DRAG, IGNORE }

    private static final int EDGE_DP = 56;
    private static final int SCROLL_DP = 12;
    private static final int LIFT_DP = 6;

    private final RecyclerView list;
    private final NotesAdapter adapter;
    private final Host host;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final int slop;
    private final int longPressTimeout;
    private final float density;
    private final Runnable openMenu = this::openMenuNow;

    private Phase phase = Phase.IDLE;
    private View row;
    private float downX;
    private float downY;
    private float lastY;
    private float grabOffset;
    private int dragPosition = RecyclerView.NO_POSITION;
    private boolean moved;
    private RecyclerView.ItemAnimator savedAnimator;
    private final View.OnLayoutChangeListener keepUnderFinger = this::keepUnderFinger;

    NoteGestures(final RecyclerView list, final NotesAdapter adapter, final Host host) {
        this.list = list;
        this.adapter = adapter;
        this.host = host;
        this.slop = ViewConfiguration.get(list.getContext()).getScaledTouchSlop();
        this.longPressTimeout = ViewConfiguration.getLongPressTimeout();
        this.density = list.getResources().getDisplayMetrics().density;
        // A change animation replaces the row's view with a new one. The gesture would then hold a
        // view that is no longer in the list, so the highlight is applied in place instead.
        if (list.getItemAnimator() instanceof SimpleItemAnimator) {
            ((SimpleItemAnimator) list.getItemAnimator()).setSupportsChangeAnimations(false);
        }
    }

    @Override
    public boolean onInterceptTouchEvent(final RecyclerView rv, final MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                reset();
                row = rv.findChildViewUnder(e.getX(), e.getY());
                if (row != null) {
                    phase = Phase.PRESSED;
                    downX = e.getX();
                    downY = e.getY();
                    handler.postDelayed(openMenu, longPressTimeout);
                }
                return false;
            case MotionEvent.ACTION_MOVE:
                if (phase == Phase.PRESSED && distance(e) > slop) {
                    // Not a long press: the row is scrolled or tapped as usual.
                    cancelTimer();
                    phase = Phase.IDLE;
                }
                return isOwning();
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                cancelTimer();
                return isOwning();
            default:
                return isOwning();
        }
    }

    @Override
    public void onTouchEvent(final RecyclerView rv, final MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                if (phase == Phase.MENU && distance(e) > slop) {
                    if (host.dragAllowed() && row != null) {
                        startDrag();
                    } else {
                        phase = Phase.IGNORE;
                    }
                    host.dismissMenu();
                }
                if (phase == Phase.DRAG) {
                    dragTo(e);
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (phase == Phase.DRAG) {
                    endDrag();
                    if (moved) {
                        host.orderChanged(adapter.idsInOrder());
                    }
                } else if (phase == Phase.IGNORE) {
                    adapter.clearPressed();
                }
                reset();
                break;
            default:
                break;
        }
    }

    @Override
    public void onRequestDisallowInterceptTouchEvent(final boolean disallowIntercept) {
        // Nothing to do: the list is not nested in another scrolling view.
    }

    void menuClosed() {
        if (phase == Phase.DRAG) {
            return;
        }
        if (phase == Phase.MENU) {
            phase = Phase.IDLE;
        }
        adapter.clearPressed();
    }

    void cancel() {
        if (phase == Phase.DRAG) {
            endDrag();
        }
        adapter.clearPressed();
        reset();
    }

    private void openMenuNow() {
        if (phase != Phase.PRESSED || row == null || !host.menuAllowed()) {
            return;
        }
        final long id = adapter.idAt(list.getChildAdapterPosition(row));
        if (id < 0) {
            return;
        }
        phase = Phase.MENU;
        row.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        adapter.setPressed(id);
        host.showMenu(id, row, downX, downY);
    }

    private boolean isOwning() {
        return phase == Phase.MENU || phase == Phase.DRAG || phase == Phase.IGNORE;
    }

    private void startDrag() {
        // Take the row again from the press point, so a view replaced while the menu was open is not used.
        row = list.findChildViewUnder(downX, downY);
        dragPosition = row == null ? RecyclerView.NO_POSITION : list.getChildAdapterPosition(row);
        if (dragPosition == RecyclerView.NO_POSITION) {
            phase = Phase.IGNORE;
            return;
        }
        phase = Phase.DRAG;
        moved = false;
        lastY = downY;
        grabOffset = downY - row.getTop();
        row.setTranslationZ(LIFT_DP * density);
        row.addOnLayoutChangeListener(keepUnderFinger);
        // Animated steps make the other rows arrive late. Without animation they follow the finger.
        savedAnimator = list.getItemAnimator();
        list.setItemAnimator(null);
    }

    private void dragTo(final MotionEvent e) {
        lastY = e.getY();
        row.setTranslationY(lastY - grabOffset - row.getTop());

        final View under = rowUnder(lastY);
        if (under != null) {
            final int target = list.getChildAdapterPosition(under);
            if (target != RecyclerView.NO_POSITION && target != dragPosition) {
                final float middle = under.getTop() + under.getHeight() / 2f;
                final boolean passed = target > dragPosition ? lastY > middle : lastY < middle;
                if (passed) {
                    adapter.move(dragPosition, target);
                    dragPosition = target;
                    moved = true;
                }
            }
        }

        final int edge = Math.round(EDGE_DP * density);
        final int step = Math.round(SCROLL_DP * density);
        if (lastY < edge) {
            list.scrollBy(0, -step);
        } else if (lastY > list.getHeight() - edge) {
            list.scrollBy(0, step);
        }
    }

    private View rowUnder(final float y) {
        for (int i = 0; i < list.getChildCount(); i++) {
            final View child = list.getChildAt(i);
            if (child != row && y >= child.getTop() && y < child.getBottom()) {
                return child;
            }
        }
        return null;
    }

    private void keepUnderFinger(final View view, final int left, final int top, final int right,
                                 final int bottom, final int oldLeft, final int oldTop, final int oldRight,
                                 final int oldBottom) {
        if (phase == Phase.DRAG && view == row) {
            view.setTranslationY(lastY - grabOffset - view.getTop());
        }
    }

    private void endDrag() {
        if (row != null) {
            row.removeOnLayoutChangeListener(keepUnderFinger);
            row.setTranslationY(0);
            row.setTranslationZ(0);
        }
        list.setItemAnimator(savedAnimator);
        savedAnimator = null;
        adapter.clearPressed();
    }

    private float distance(final MotionEvent e) {
        final float dx = e.getX() - downX;
        final float dy = e.getY() - downY;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    private void cancelTimer() {
        handler.removeCallbacks(openMenu);
    }

    private void reset() {
        cancelTimer();
        phase = Phase.IDLE;
        row = null;
        dragPosition = RecyclerView.NO_POSITION;
        moved = false;
    }
}
