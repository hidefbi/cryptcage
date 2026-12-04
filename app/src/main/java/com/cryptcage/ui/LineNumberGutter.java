/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.widget.EditText;

import com.cryptcage.utils.TextStats;

/**
 * Line numbers beside the note body. A number goes on the first wrapped line of each real line,
 * so a long line that wraps keeps one number. The gutter sits in the same scroll view as the
 * field, so the two scroll together.
 */
public class LineNumberGutter extends View {

    private static final float PADDING_DP = 10f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float padding;
    private EditText source;
    private int digits = 1;

    public LineNumberGutter(final Context context, final AttributeSet attrs) {
        super(context, attrs);
        padding = PADDING_DP * context.getResources().getDisplayMetrics().density;
        paint.setTextAlign(Paint.Align.RIGHT);
        final TypedValue color = new TypedValue();
        context.getTheme().resolveAttribute(
                com.google.android.material.R.attr.colorOnSurfaceVariant, color, true);
        paint.setColor(color.data);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** The field whose lines are numbered. Call once, before the field is shown. */
    public void setSource(final EditText field) {
        source = field;
        paint.setTextSize(field.getTextSize() * 0.8f);
        paint.setTypeface(field.getTypeface());
        field.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
                invalidate());
    }

    /** Called when the line count changes. Hides the gutter above the limit. */
    public void setLineCount(final int lines) {
        digits = String.valueOf(lines).length();
        setVisibility(TextStats.showsGutter(lines) ? VISIBLE : GONE);
        requestLayout();
        invalidate();
    }

    @Override
    protected void onMeasure(final int widthSpec, final int heightSpec) {
        final int width = Math.round(paint.measureText("0") * digits + padding);
        setMeasuredDimension(resolveSize(width, widthSpec), resolveSize(0, heightSpec));
    }

    @Override
    protected void onDraw(final Canvas canvas) {
        super.onDraw(canvas);
        final Layout layout = source == null ? null : source.getLayout();
        if (layout == null) {
            return;
        }
        final CharSequence text = source.getText();
        final int[] own = new int[2];
        final int[] field = new int[2];
        getLocationInWindow(own);
        source.getLocationInWindow(field);
        final float offset = field[1] - own[1] + source.getTotalPaddingTop();
        final float right = getWidth() - padding / 2;
        int number = 0;
        for (int line = 0; line < layout.getLineCount(); line++) {
            final int start = layout.getLineStart(line);
            final boolean first = start == 0 || text.charAt(start - 1) == '\n';
            if (first) {
                number++;
            }
            if (offset + layout.getLineTop(line) > getHeight()) {
                break;
            }
            if (first && offset + layout.getLineBottom(line) >= 0) {
                canvas.drawText(String.valueOf(number), right, offset + layout.getLineBaseline(line), paint);
            }
        }
    }
}
