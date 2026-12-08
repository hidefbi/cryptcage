/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.ui;

import java.util.List;

import android.content.Context;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.AlignmentSpan;
import android.text.style.BulletSpan;
import android.text.style.QuoteSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.text.style.UnderlineSpan;
import android.util.TypedValue;

import com.cryptcage.utils.MarkdownParser;
import com.cryptcage.utils.MarkdownParser.Block;
import com.cryptcage.utils.MarkdownParser.Run;

final class MarkdownPreview {

    private static final float[] HEADING_SIZES = {1.6f, 1.4f, 1.25f, 1.1f, 1f, 1f};
    private static final String DIVIDER = "——————————";
    private static final int FLAGS = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE;

    private MarkdownPreview() {
    }

    static CharSequence render(final Context context, final String source) {
        final int gap = Math.round(16 * context.getResources().getDisplayMetrics().density);
        final int quoteColor = themeColor(context, com.google.android.material.R.attr.colorOutline);
        final List<Block> blocks = MarkdownParser.parse(source);
        final SpannableStringBuilder out = new SpannableStringBuilder();
        for (final Block block : blocks) {
            final int start = out.length();
            switch (block.kind) {
                case CODE:
                    appendRuns(out, block.runs);
                    break;
                case RULE:
                    out.append(DIVIDER);
                    break;
                case NUMBERED:
                    out.append(String.valueOf(block.level)).append(". ");
                    appendRuns(out, block.runs);
                    break;
                default:
                    appendRuns(out, block.runs);
                    break;
            }
            out.append('\n');
            final int end = out.length();
            switch (block.kind) {
                case HEADING:
                    out.setSpan(new RelativeSizeSpan(HEADING_SIZES[Math.min(block.level, 6) - 1]),
                            start, end, FLAGS);
                    out.setSpan(new StyleSpan(Typeface.BOLD), start, end, FLAGS);
                    break;
                case QUOTE:
                    out.setSpan(new QuoteSpan(quoteColor), start, end, FLAGS);
                    break;
                case BULLET:
                    out.setSpan(new BulletSpan(gap), start, end, FLAGS);
                    break;
                case CODE:
                    out.setSpan(new TypefaceSpan("monospace"), start, end, FLAGS);
                    break;
                default:
                    break;
            }
            if (block.right) {
                out.setSpan(new AlignmentSpan.Standard(Layout.Alignment.ALIGN_OPPOSITE), start, end, FLAGS);
            }
        }
        if (out.length() > 0) {
            out.delete(out.length() - 1, out.length());
        }
        return out;
    }

    private static void appendRuns(final SpannableStringBuilder out, final List<Run> runs) {
        for (final Run run : runs) {
            final int start = out.length();
            out.append(run.text);
            final int end = out.length();
            if (run.bold) {
                out.setSpan(new StyleSpan(Typeface.BOLD), start, end, FLAGS);
            }
            if (run.italic) {
                out.setSpan(new StyleSpan(Typeface.ITALIC), start, end, FLAGS);
            }
            if (run.code) {
                out.setSpan(new TypefaceSpan("monospace"), start, end, FLAGS);
            }
            if (run.underline) {
                out.setSpan(new UnderlineSpan(), start, end, FLAGS);
            }
            if (run.strike) {
                out.setSpan(new StrikethroughSpan(), start, end, FLAGS);
            }
        }
    }

    private static int themeColor(final Context context, final int attr) {
        final TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(attr, value, true);
        return value.data;
    }
}
