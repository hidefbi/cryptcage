/*
 * Copyright (C) Ludovico de Nittis
 * Modified by hidefbi, 2026. The changes are listed in NOTICE.md.
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.ui;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import com.cryptcage.app.App;
import com.cryptcage.utils.VaultException;
import com.cryptcage.R;

/**
 * Shows a stored PDF one page at a time. Pages are rendered inside the app,
 * so the FLAG_SECURE protection applies and no external viewer is involved.
 */
public class FileViewActivity extends SecureActivity {

    private PdfRenderer renderer;
    private ParcelFileDescriptor descriptor;
    private ImageView pageView;
    private TextView pageLabel;
    private Button prevButton;
    private Button nextButton;
    private Bitmap shown;
    private int pageIndex;
    /** Largest page kept in memory, in pixels (about 32 MB in ARGB_8888). Bigger pages are drawn smaller. */
    private static final long MAX_PAGE_PIXELS = 8_000_000L;

    @Override
    protected void onCreate(final Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirectIfLocked()) {
            return;
        }
        setContentView(R.layout.activity_file_view);
        setSupportActionBar(findViewById(R.id.toolbar));
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        pageView = findViewById(R.id.pageImage);
        pageLabel = findViewById(R.id.pageLabel);
        prevButton = findViewById(R.id.buttonPrev);
        nextButton = findViewById(R.id.buttonNext);
        prevButton.setOnClickListener(v -> showPage(pageIndex - 1));
        nextButton.setOnClickListener(v -> showPage(pageIndex + 1));

        final File copy = copyPdf(getIntent().getLongExtra(EXTRA_NOTE_ID, -1L));
        if (copy == null || !openRenderer(copy)) {
            Toast.makeText(this, R.string.toast_pdfFailed, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        showPage(0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!App.isUnlocked()) {
            redirectIfLocked();
        }
    }

    @Override
    public boolean onOptionsItemSelected(final android.view.MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (renderer != null) {
            renderer.close();
        }
        if (descriptor != null) {
            try {
                descriptor.close();
            } catch (IOException ignored) {
                // the renderer is already closed; nothing else to release
            }
        }
        if (shown != null) {
            shown.recycle();
        }
    }

    /**
     * Writes the PDF to a file in the app cache, one block at a time, so the whole file is never
     * held in memory. Null when the note is missing or the copy fails.
     */
    private File copyPdf(final long id) {
        final App.Session session = App.session();
        if (session == null) {
            return null;
        }
        final File file = new File(getCacheDir(), "view-" + System.nanoTime() + ".pdf");
        try {
            if (!session.vault.summary(id).file) {
                return null;
            }
            try (FileOutputStream out = new FileOutputStream(file)) {
                session.vault.copyFile(id, out);
                out.getFD().sync();
            }
            return file;
        } catch (VaultException | IOException | RuntimeException e) {
            file.delete();
            return null;
        }
    }

    /**
     * PdfRenderer needs a seekable file. The file is removed as soon as it is open: the open
     * descriptor keeps the data, so nothing is left in the cache.
     */
    private boolean openRenderer(final File file) {
        try {
            descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
            file.delete();
            renderer = new PdfRenderer(descriptor);
            return true;
        } catch (IOException | RuntimeException e) {
            file.delete();
            return false;
        }
    }

    private void showPage(final int index) {
        if (renderer == null || index < 0 || index >= renderer.getPageCount()) {
            return;
        }
        pageIndex = index;
        // The old page goes first, so two full pages are never in memory at the same time.
        if (shown != null) {
            shown.recycle();
            shown = null;
        }
        pageView.setImageDrawable(null);
        try {
            shown = renderPage(index);
            pageView.setImageBitmap(shown);
        } catch (RuntimeException | OutOfMemoryError e) {
            Toast.makeText(this, R.string.toast_pdfPageFailed, Toast.LENGTH_LONG).show();
        }
        final int count = renderer.getPageCount();
        pageLabel.setText(getString(R.string.pdf_page, index + 1, count));
        prevButton.setEnabled(index > 0);
        nextButton.setEnabled(index < count - 1);
    }

    /**
     * Renders a page at screen width, scaled down when it is very tall or wide. The caller owns
     * the bitmap and recycles it.
     */
    private Bitmap renderPage(final int index) {
        final PdfRenderer.Page page = renderer.openPage(index);
        try {
            if (page.getWidth() <= 0 || page.getHeight() <= 0) {
                throw new IllegalStateException("empty page");
            }
            int width = getResources().getDisplayMetrics().widthPixels;
            int height = Math.max(1, Math.round(width * page.getHeight() / (float) page.getWidth()));
            if ((long) width * height > MAX_PAGE_PIXELS) {
                final double scale = Math.sqrt(MAX_PAGE_PIXELS / ((double) width * height));
                width = Math.max(1, (int) (width * scale));
                height = Math.max(1, (int) (height * scale));
            }
            final Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            try {
                bitmap.eraseColor(Color.WHITE);
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            } catch (RuntimeException | OutOfMemoryError e) {
                bitmap.recycle();
                throw e;
            }
            return bitmap;
        } finally {
            page.close();
        }
    }
}
