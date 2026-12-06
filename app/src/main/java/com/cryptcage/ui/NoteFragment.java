/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.view.inputmethod.InputMethodManager;
import android.widget.ImageView;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.MultiAutoCompleteTextView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.preference.PreferenceManager;

import com.cryptcage.app.App;
import com.cryptcage.app.Tasks;
import com.cryptcage.utils.FileKinds;
import com.cryptcage.utils.Draft;
import com.cryptcage.utils.DraftStore;
import com.cryptcage.utils.FileTypes;
import com.cryptcage.utils.TagText;
import com.cryptcage.utils.TextHistory;
import com.cryptcage.utils.TextStats;
import com.cryptcage.utils.VaultException;
import com.cryptcage.utils.VaultSession;
import com.cryptcage.R;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/**
 * One note, or one stored file, read and edited in place. The same screen serves the list's
 * detail pane on wide displays and NoteActivity on phones.
 * A stored text file shows its name and text, and PDF files are opened by the caller instead.
 */
public class NoteFragment extends Fragment {

    /** Told when the note changes or goes away, so the host can refresh or close the screen. */
    public interface Listener {
        void onNoteChanged(long noteId);

        /** A save finished. A phone screen for one note closes here and returns to the list. */
        void onNoteSaved(long noteId);

        void onNoteRemoved();

        /** Export runs in the host, which registers its file picker before the screen starts. */
        void onExportNote(long noteId);
    }

    private static final String ARG_NOTE = "note_id";
    private static final String ARG_TWO_PANE = "two_pane";
    private static final String STATE_EDITING = "editing";
    private static final String STATE_TITLE = "title";
    private static final String STATE_TAGS = "tags";
    private static final String STATE_BODY = "body";

    private long noteId;
    private boolean twoPane;
    private boolean editing;
    private boolean fileMode;
    private boolean canEdit;
    private boolean canView;
    private boolean starred;
    /** A read-only note cannot be edited, starred or deleted. */
    private boolean readOnly;
    private byte[] originalData;
    private String originalTitle = "";
    private String originalTags = "";
    private String originalBody = "";
    /** True once the note has been shown, so returning to the screen re-reads it. */
    private boolean loaded;
    /** True while a read runs on the worker thread. */
    private boolean loading;
    /** Saved state to restore once the note is read, when an edit was in progress. */
    private Bundle pendingRestore;

    private static final int FIELD_TITLE = 0;
    private static final int FIELD_TAGS = 1;
    private static final int FIELD_BODY = 2;
    /** Typing stops for this long before the draft is written. Locking writes it at once. */
    private static final long DRAFT_DELAY_MS = 500;
    /** Typing pauses this long before the counts and line numbers are updated. */
    private static final long STATS_DELAY_MS = 150;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable autosave = this::saveDraftNow;
    /** Run by App.lock before the vault closes, so the latest text is kept as a draft. */
    private final Runnable flushDraft = this::saveDraftNow;
    /** Set after a draft could not be written, until one can. Keeps the warning to once. */
    private boolean draftWarned;
    /** Undo history of each field. Undo works on the field that was changed last. */
    private TextHistory[] histories;
    private int lastField = FIELD_BODY;
    /** True while the screen sets the text itself, so that is not recorded as an edit. */
    private boolean replaying;
    /** Title, tags and body as they were when editing started. Undo all goes back to them. */
    private String[] editStart;
    /** The text from before the last undo all. Redo all uses it. Cleared when the user types. */
    private String[] beforeUndoAll;
    private LineNumberGutter bodyGutter;
    private TextView statsView;
    /** Focus mode hides the toolbar and the tags while editing. Only the title and the text stay. */
    private boolean focusMode;
    private View focusBar;
    /** Preview of the body as Markdown. Shown in place of the body field, and never saved. */
    private boolean previewing;
    private View bodyRow;
    private TextView previewView;
    /** The counts and the Edit / Preview switch, shown while editing and not in focus mode. */
    private View bottomBar;
    private MaterialButtonToggleGroup viewToggle;
    private final Runnable refreshStats = this::updateStats;

    /** What is read from the vault for one note. It is built on the worker thread. */
    private static final class Loaded {
        boolean fileMode;
        boolean canEdit;
        boolean canView;
        boolean starred;
        boolean readOnly;
        byte[] data;
        String title;
        String tags;
        String body;
        ArrayList<String> knownTags;
    }

    private MaterialToolbar toolbar;
    private View readGroup;
    private View editGroup;
    private View loadingView;
    private TextView titleView;
    private TextView tagsView;
    private TextView bodyView;
    private TextView emptyView;
    private TextInputLayout titleLayout;
    private View tagsLayout;
    private TextInputEditText titleField;
    private MultiAutoCompleteTextView tagsField;
    /** Shows the tags in tagsField as chips. Each chip's close icon removes its tag. */
    private ChipGroup tagChips;
    /** Where a new tag is typed. A comma, Done or losing focus turns the text into a tag. */
    private AutoCompleteTextView tagInput;
    private TextInputEditText bodyField;

    /** A fragment for the note with this id. A negative id starts a new note in edit mode. */
    public static NoteFragment newInstance(final long noteId, final boolean twoPane) {
        final NoteFragment fragment = new NoteFragment();
        final Bundle args = new Bundle();
        args.putLong(ARG_NOTE, noteId);
        args.putBoolean(ARG_TWO_PANE, twoPane);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public View onCreateView(final LayoutInflater inflater, final ViewGroup container, final Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_note, container, false);
    }

    @Override
    public void onViewCreated(final View view, final Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        toolbar = view.findViewById(R.id.toolbar);
        readGroup = view.findViewById(R.id.read_group);
        editGroup = view.findViewById(R.id.edit_group);
        loadingView = view.findViewById(R.id.note_loading);
        titleView = view.findViewById(R.id.note_title);
        tagsView = view.findViewById(R.id.note_tags);
        bodyView = view.findViewById(R.id.note_body);
        emptyView = view.findViewById(R.id.note_empty);
        titleLayout = view.findViewById(R.id.title_layout);
        tagsLayout = view.findViewById(R.id.tags_layout);
        titleField = view.findViewById(R.id.field_title);
        tagsField = view.findViewById(R.id.field_tags);
        tagChips = view.findViewById(R.id.tag_chips);
        tagInput = view.findViewById(R.id.field_tag_input);
        bodyField = view.findViewById(R.id.field_body);
        bodyGutter = view.findViewById(R.id.body_gutter);
        statsView = view.findViewById(R.id.note_stats);
        bodyGutter.setSource(bodyField);
        focusBar = view.findViewById(R.id.focus_bar);
        bodyRow = view.findViewById(R.id.body_row);
        bodyRow.setBackground(bodyPanelBackground(requireContext()));
        previewView = view.findViewById(R.id.note_preview);
        bottomBar = view.findViewById(R.id.bottom_bar);
        viewToggle = view.findViewById(R.id.view_toggle);
        viewToggle.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                setPreview(checkedId == R.id.view_preview);
            }
        });
        editGroup.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> fitBodyToScreen());
        bodyRow.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> fitBodyToScreen());
        previewView.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> fitBodyToScreen());
        final ImageButton exitFocus = view.findViewById(R.id.focus_exit);
        exitFocus.setImageDrawable(SecureActivity.themeDrawable(requireContext(),
                androidx.appcompat.R.attr.actionModeCloseDrawable));
        exitFocus.setOnClickListener(v -> setFocusMode(false));
        histories = new TextHistory[]{new TextHistory(""), new TextHistory(""), new TextHistory("")};
        titleField.addTextChangedListener(fieldWatcher(FIELD_TITLE, titleField));
        tagsField.addTextChangedListener(fieldWatcher(FIELD_TAGS, tagsField));
        tagsField.addTextChangedListener(afterEdit(this::renderTagChips));
        bodyField.addTextChangedListener(fieldWatcher(FIELD_BODY, bodyField));

        twoPane = requireArguments().getBoolean(ARG_TWO_PANE, false);
        noteId = requireArguments().getLong(ARG_NOTE, -1L);

        final App.Session session = App.session();
        if (session == null) {
            removedLater();
            return;
        }
        tagInput.addTextChangedListener(afterEdit(this::commitTagsWithSeparator));
        tagInput.setOnEditorActionListener((field, actionId, event) -> {
            commitTagInput();
            tagInput.setVisibility(View.GONE);
            return true;
        });
        tagInput.setOnFocusChangeListener((field, hasFocus) -> {
            if (!hasFocus) {
                commitTagInput();
                if (tagInput.length() == 0) {
                    tagInput.setVisibility(View.GONE);
                }
            }
        });

        toolbar.inflateMenu(R.menu.note);
        toolbar.setOnMenuItemClickListener(this::onMenuItem);
        toolbar.setNavigationOnClickListener(v -> onNavigation());

        final boolean restoring = savedInstanceState != null
                && savedInstanceState.getBoolean(STATE_EDITING, false);
        if (noteId < 0) {
            fileMode = false;
            canEdit = true;
            canView = true;
            loadTags();
            enterEdit();
            if (restoring) {
                restoreFields(savedInstanceState);
            }
        } else {
            pendingRestore = restoring ? savedInstanceState : null;
            showLoading();
            load();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        // The first read is started by onViewCreated. Returning to a screen that is not being
        // edited reads the note again, since it may have changed elsewhere.
        if (toolbar == null || editing || noteId < 0 || !loaded) {
            return;
        }
        load();
    }

    /** Reads the note on the worker thread, then shows it on the UI thread. */
    private void load() {
        if (loading) {
            return;
        }
        loading = true;
        final long id = noteId;
        Tasks.io(() -> {
            final Loaded in = readNote(id);
            Tasks.ui(() -> {
                loading = false;
                if (!isAdded()) {
                    return;
                }
                if (in == null) {
                    removedLater();
                    return;
                }
                apply(in);
            });
        });
    }

    /** Shows a spinner in place of the note until the first read is done. */
    private void showLoading() {
        loadingView.setVisibility(View.VISIBLE);
        readGroup.setVisibility(View.GONE);
        editGroup.setVisibility(View.GONE);
    }

    /** Shows what {@link #readNote} read. If an edit was being restored, the screen goes back into it. */
    private void apply(final Loaded in) {
        loadingView.setVisibility(View.GONE);
        loaded = true;
        fileMode = in.fileMode;
        canEdit = in.canEdit;
        canView = in.canView;
        starred = in.starred;
        readOnly = in.readOnly;
        originalData = in.data;
        originalTitle = in.title;
        originalTags = in.tags;
        originalBody = in.body;
        tagInput.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_dropdown_item_1line, in.knownTags));
        final Bundle restore = pendingRestore;
        pendingRestore = null;
        if (restore != null && canEdit) {
            enterEdit();
            restoreFields(restore);
        } else if (!editing) {
            showRead();
        }
    }

    /** For a new note only the list of known tags is needed. */
    private void loadTags() {
        Tasks.io(() -> {
            final App.Session session = App.session();
            final ArrayList<String> known = session == null
                    ? new ArrayList<>() : new ArrayList<>(session.vault.tagCounts().keySet());
            Tasks.ui(() -> {
                if (isAdded() && tagsField != null) {
                    tagInput.setAdapter(new ArrayAdapter<>(requireContext(),
                            android.R.layout.simple_dropdown_item_1line, known));
                }
            });
        });
    }

    private void restoreFields(final Bundle state) {
        titleField.setText(state.getString(STATE_TITLE, ""));
        tagsField.setText(state.getString(STATE_TAGS, ""));
        bodyField.setText(state.getString(STATE_BODY, ""));
    }

    @Override
    public void onSaveInstanceState(final Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_EDITING, editing);
        if (editing) {
            outState.putString(STATE_TITLE, titleField.getText().toString());
            outState.putString(STATE_TAGS, tagsField.getText().toString());
            outState.putString(STATE_BODY, bodyField.getText().toString());
        }
    }

    /** Leaves edit mode if it is on. Returns true when the back press was used here. */
    public boolean handleBack() {
        if (!editing) {
            return false;
        }
        cancelEdit();
        return true;
    }

    private Listener listener() {
        return (Listener) requireActivity();
    }

    /** Reports a removed note after the current fragment transaction, never inside it. */
    private void removedLater() {
        final View view = getView();
        if (view != null) {
            view.post(() -> {
                if (isAdded()) {
                    listener().onNoteRemoved();
                }
            });
        }
    }

    /**
     * Reads the stored note or file. Runs on the worker thread, never on the UI thread.
     * Returns null if the note no longer exists.
     */
    private static Loaded readNote(final long id) {
        final App.Session session = App.session();
        if (session == null) {
            return null;
        }
        try {
            final Loaded in = new Loaded();
            final VaultSession.Summary note = session.vault.summary(id);
            if (note.file) {
                final byte[] stored = session.vault.fileData(id);
                final FileTypes.Check check = FileTypes.check(note.fileName, stored);
                in.fileMode = true;
                in.canEdit = check.editable() && !note.readOnly;
                in.canView = check.text();
                in.readOnly = note.readOnly;
                in.starred = false;
                in.data = stored;
                in.title = nullToEmpty(note.fileName);
                in.tags = "";
                in.body = in.canView ? new String(stored, StandardCharsets.UTF_8) : "";
            } else {
                in.fileMode = false;
                in.canEdit = !note.readOnly;
                in.canView = true;
                in.readOnly = note.readOnly;
                in.starred = note.starred;
                in.data = null;
                in.title = nullToEmpty(note.title);
                in.tags = nullToEmpty(note.tags);
                in.body = session.vault.body(id);
            }
            in.knownTags = new ArrayList<>(session.vault.tagCounts().keySet());
            return in;
        } catch (VaultException e) {
            return null;
        }
    }

    private void showRead() {
        editing = false;
        App.removeBeforeLock(flushDraft);
        readGroup.setVisibility(View.VISIBLE);
        editGroup.setVisibility(View.GONE);

        titleView.setText(originalTitle.isEmpty() ? getString(R.string.no_title) : originalTitle);
        tagsView.setText(originalTags);
        tagsView.setVisibility(originalTags.isEmpty() ? View.GONE : View.VISIBLE);
        final String body = canView ? originalBody : "";
        bodyView.setText(body);
        bodyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSize());
        bodyView.setVisibility(body.isEmpty() ? View.GONE : View.VISIBLE);
        if (!canView) {
            emptyView.setText(R.string.file_noPreview);
            emptyView.setVisibility(View.VISIBLE);
        } else if (body.isEmpty()) {
            emptyView.setText(R.string.no_textNote);
            emptyView.setVisibility(View.VISIBLE);
        } else {
            emptyView.setVisibility(View.GONE);
        }
        updateToolbar();
    }

    private void enterEdit() {
        if (!canEdit) {
            return;
        }
        editing = true;
        replaying = true;
        titleField.setText(originalTitle);
        tagsField.setText(originalTags);
        bodyField.setText(originalBody);
        replaying = false;
        editStart = currentTexts();
        beforeUndoAll = null;
        resetHistories();
        titleField.setHint(getString(fileMode ? R.string.file_hint_name : R.string.hint_field_title));
        tagsLayout.setVisibility(fileMode ? View.GONE : View.VISIBLE);
        readGroup.setVisibility(View.GONE);
        editGroup.setVisibility(View.VISIBLE);
        updateToolbar();
        updateStats();
        App.addBeforeLock(flushDraft);
        offerDraft();
    }

    /** Navigation icon: a close icon while editing, back on a phone, none in the two-pane layout. */
    private void updateToolbar() {
        if (editing) {
            toolbar.setNavigationIcon(SecureActivity.themeDrawable(requireContext(),
                    androidx.appcompat.R.attr.actionModeCloseDrawable));
            toolbar.setNavigationContentDescription(R.string.action_cancelEdit);
        } else if (twoPane) {
            toolbar.setNavigationIcon(null);
        } else {
            toolbar.setNavigationIcon(SecureActivity.themeDrawable(requireContext(),
                    androidx.appcompat.R.attr.homeAsUpIndicator));
            toolbar.setNavigationContentDescription(null);
        }

        toolbar.setTitle(editing ? getString(R.string.action_edit) : "");
        final Menu menu = toolbar.getMenu();
        menu.findItem(R.id.action_starred)
                .setVisible(!editing && !fileMode && !readOnly)
                .setIcon(starred ? R.drawable.icon_star : R.drawable.icon_star_outline);
        menu.findItem(R.id.action_edit).setVisible(!editing && canEdit);
        menu.findItem(R.id.action_save).setVisible(editing);
        menu.findItem(R.id.action_share).setVisible(!editing && !fileMode);
        menu.findItem(R.id.action_copyToClipboard).setVisible(!editing && !fileMode && !readOnly);
        menu.findItem(R.id.action_exportFile).setVisible(!editing);
        menu.findItem(R.id.action_delete).setVisible(!editing && !readOnly);
        menu.findItem(R.id.action_undo).setVisible(editing);
        menu.findItem(R.id.action_redo).setVisible(editing);
        menu.findItem(R.id.action_undoAll).setVisible(editing);
        menu.findItem(R.id.action_redoAll).setVisible(editing);
        menu.findItem(R.id.action_focus).setVisible(editing);
        updateUndoItems();
        applyFocusMode();
        applyPreview();
    }

    private void onNavigation() {
        if (editing) {
            cancelEdit();
        } else {
            requireActivity().getOnBackPressedDispatcher().onBackPressed();
        }
    }

    private boolean onMenuItem(final MenuItem item) {
        final int id = item.getItemId();
        if (id == R.id.action_starred) {
            toggleStar();
        } else if (id == R.id.action_undo) {
            undoEdit();
        } else if (id == R.id.action_redo) {
            redoEdit();
        } else if (id == R.id.action_undoAll) {
            confirmUndoAll();
        } else if (id == R.id.action_redoAll) {
            redoAll();
        } else if (id == R.id.action_focus) {
            setFocusMode(true);
        } else if (id == R.id.action_edit) {
            enterEdit();
        } else if (id == R.id.action_save) {
            save();
        } else if (id == R.id.action_exportFile) {
            listener().onExportNote(noteId);
        } else if (id == R.id.action_copyToClipboard) {
            ClipboardTimer.copy(requireContext(), originalBody);
            Toast.makeText(requireContext(), R.string.toast_copiedToClipboard, Toast.LENGTH_SHORT).show();
        } else if (id == R.id.action_share) {
            share();
        } else if (id == R.id.action_delete) {
            confirmDelete();
        } else {
            return false;
        }
        return true;
    }

    private void cancelEdit() {
        if (!isChanged()) {
            discardEdit();
            return;
        }
        new AlertDialog.Builder(requireContext())
                .setMessage(R.string.dialog_backNoSave)
                .setCancelable(false)
                .setPositiveButton(R.string.action_discardDraft, (dialog, which) -> discardEdit())
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void discardEdit() {
        discardDrafts(noteId);
        if (noteId < 0) {
            listener().onNoteRemoved();
        } else {
            showRead();
        }
    }

    private boolean isChanged() {
        return !originalTitle.equals(titleField.getText().toString())
                || !originalTags.equals(tagsField.getText().toString())
                || !tagInput.getText().toString().trim().isEmpty()
                || !originalBody.equals(bodyField.getText().toString());
    }

    private void save() {
        final App.Session session = App.session();
        if (session == null) {
            return;
        }
        commitTagInput();
        final String title = titleField.getText().toString();
        final String body = bodyField.getText().toString();
        if (fileMode) {
            saveFile(session, title, body);
        } else {
            saveNote(session, title, body, tagsField.getText().toString());
        }
    }

    private void saveNote(final App.Session session, final String title, final String body, final String tags) {
        if (body.getBytes(StandardCharsets.UTF_8).length > VaultSession.MAX_NOTE_BYTES) {
            toast(R.string.toast_noteTooLarge);
            return;
        }
        final long previous = noteId;
        final long id;
        try {
            if (noteId < 0) {
                id = session.vault.addNote(title, body, tags);
            } else {
                session.vault.updateNote(noteId, title, body, tags);
                id = noteId;
            }
        } catch (VaultException e) {
            toast(VaultMessages.messageFor(e.getReason()));
            return;
        }
        noteId = id;
        originalTitle = title;
        originalTags = tags;
        originalBody = body;
        discardDrafts(previous, id);
        finishSaved(id);
    }

    /**
     * Saves a stored text file. The name keeps the original extension.
     * If the text was not touched, the original bytes are written back unchanged.
     */
    private void saveFile(final App.Session session, final String title, final String body) {
        final String name = FileTypes.cleanFileName(withOriginalExtension(title, originalTitle));
        if (name == null) {
            toast(R.string.toast_nameInvalid);
            return;
        }
        final boolean textChanged = !body.equals(originalBody);
        final byte[] data = textChanged ? body.getBytes(StandardCharsets.UTF_8) : originalData;
        if (data.length > FileKinds.MAX_FILE_BYTES) {
            toast(R.string.toast_tooLarge);
            return;
        }
        try {
            session.vault.replaceFile(noteId, name, data);
        } catch (VaultException e) {
            toast(VaultMessages.messageFor(e.getReason()));
            return;
        }
        originalTitle = name;
        originalBody = body;
        originalData = data.clone();
        finishSaved(noteId);
    }

    private void finishSaved(final long id) {
        App.persist(requireContext());
        toast(R.string.toast_success_newNote);
        editing = false;
        showRead();
        listener().onNoteSaved(id);
    }

    private void toggleStar() {
        final App.Session session = App.session();
        if (session == null) {
            return;
        }
        try {
            session.vault.setStarred(noteId, !starred);
        } catch (VaultException e) {
            toast(VaultMessages.messageFor(e.getReason()));
            return;
        }
        starred = !starred;
        App.persist(requireContext());
        updateToolbar();
        listener().onNoteChanged(noteId);
    }

    private void confirmDelete() {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.title_deleteNote)
                .setMessage(R.string.dialog_deleteNote)
                .setPositiveButton(R.string.yes, (dialog, which) -> {
                    final App.Session session = App.session();
                    if (session != null) {
                        try {
                            session.vault.delete(noteId);
                        } catch (VaultException e) {
                            toast(VaultMessages.messageFor(e.getReason()));
                            return;
                        }
                        App.persist(requireContext());
                    }
                    discardDrafts(noteId);
                    toast(R.string.toast_success_deleteNote);
                    listener().onNoteRemoved();
                })
                .setNegativeButton(R.string.no, null)
                .show();
    }

    private void share() {
        if (fileMode) {
            return;
        }
        final Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, originalTitle);
        send.putExtra(Intent.EXTRA_TEXT, originalBody);
        startActivity(Intent.createChooser(send, getString(R.string.share_chooser)));
    }

    /** The typed name with the original extension, so that renaming never changes the file type. */
    private static String withOriginalExtension(final String title, final String original) {
        final String typed = title.trim();
        final String stem = FileTypes.kindOf(typed) == null ? typed : typed.substring(0, typed.lastIndexOf('.'));
        return stem + "." + FileTypes.extensionOf(original);
    }

    private float textSize() {
        try {
            return Float.parseFloat(PreferenceManager.getDefaultSharedPreferences(requireContext())
                    .getString("pref_textSize", getString(R.string.pref_textSize_default)));
        } catch (NumberFormatException e) {
            return 20f;
        }
    }

    @Override
    public void onPause() {
        if (editing && !fileMode) {
            saveDraftNow();
        }
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        handler.removeCallbacks(autosave);
        handler.removeCallbacks(refreshStats);
        App.removeBeforeLock(flushDraft);
        super.onDestroyView();
    }

    /** Shows the body as Markdown, or back as editable text. The preview is never saved. */
    private void setPreview(final boolean on) {
        previewing = on && editing;
        if (previewing) {
            previewView.setText(MarkdownPreview.render(requireContext(), bodyField.getText().toString()));
        }
        updateToolbar();
    }

    /** Swaps the body and the counts for the preview. Outside editing, the preview always ends. */
    private void applyPreview() {
        if (bodyRow == null || previewView == null) {
            return;
        }
        if (!editing) {
            previewing = false;
        }
        final boolean show = previewing && editing;
        bodyRow.setVisibility(show ? View.GONE : View.VISIBLE);
        statsView.setVisibility(show ? View.GONE : View.VISIBLE);
        previewView.setVisibility(show ? View.VISIBLE : View.GONE);
        if (viewToggle != null) {
            final int wanted = show ? R.id.view_preview : R.id.view_edit;
            if (viewToggle.getCheckedButtonId() != wanted) {
                viewToggle.check(wanted);
            }
        }
    }

    /** Stretches the visible body, or the preview, down to the bottom bar. */
    private void fitBodyToScreen() {
        if (!(editGroup instanceof ScrollView) || editGroup.getHeight() == 0
                || ((ScrollView) editGroup).getChildCount() == 0) {
            return;
        }
        final View shown = previewView.getVisibility() == View.VISIBLE ? previewView : bodyRow;
        if (shown.getVisibility() != View.VISIBLE) {
            return;
        }
        final View column = ((ScrollView) editGroup).getChildAt(0);
        final int wanted = Math.max(0, editGroup.getHeight() - shown.getTop() - column.getPaddingBottom());
        if (shown.getMinimumHeight() != wanted) {
            shown.setMinimumHeight(wanted);
        }
    }

    private void setFocusMode(final boolean on) {
        focusMode = on;
        applyFocusMode();
    }

    /** Hides the toolbar and the tags in focus mode. Outside editing, focus mode always ends. */
    private void applyFocusMode() {
        if (toolbar == null || focusBar == null) {
            return;
        }
        if (!editing) {
            focusMode = false;
        }
        final boolean focus = focusMode && editing;
        toolbar.setVisibility(focus ? View.GONE : View.VISIBLE);
        focusBar.setVisibility(focus ? View.VISIBLE : View.GONE);
        tagsLayout.setVisibility(focus || fileMode ? View.GONE : View.VISIBLE);
        if (bottomBar != null) {
            bottomBar.setVisibility(editing && !focus ? View.VISIBLE : View.GONE);
        }
    }

    /** Typing: the counts wait a moment, so long notes do not recount on every key. */
    private void scheduleStats() {
        handler.removeCallbacks(refreshStats);
        handler.postDelayed(refreshStats, STATS_DELAY_MS);
    }

    /** Updates the status line and the line numbers from the body text. */
    private void updateStats() {
        if (bodyField == null || statsView == null || !editing) {
            return;
        }
        handler.removeCallbacks(refreshStats);
        final CharSequence text = bodyField.getText();
        final int lines = TextStats.lines(text);
        statsView.setText(getString(R.string.stats_format, TextStats.characters(text), lines));
        bodyGutter.setLineCount(lines);
    }

    /** The rounded panel behind the note body, in the theme's container colour. */
    private static android.graphics.drawable.Drawable bodyPanelBackground(final android.content.Context context) {
        final android.util.TypedValue value = new android.util.TypedValue();
        context.getTheme().resolveAttribute(
                com.google.android.material.R.attr.colorSurfaceContainerLow, value, true);
        final android.graphics.drawable.GradientDrawable panel = new android.graphics.drawable.GradientDrawable();
        panel.setColor(value.data);
        panel.setCornerRadius(16 * context.getResources().getDisplayMetrics().density);
        return panel;
    }

    /** Rebuilds the chips from the tag text, so undo, redo and drafts show the same tags as the text. */
    private void renderTagChips() {
        if (tagChips == null || tagsField == null) {
            return;
        }
        tagChips.removeAllViews();
        for (final String tag : TagText.splitTags(tagsField.getText().toString())) {
            final Chip chip = new Chip(requireContext());
            chip.setText(tag);
            chip.setCloseIconVisible(true);
            chip.setCloseIconContentDescription(getString(R.string.action_delete));
            chip.setOnCloseIconClickListener(
                    view -> tagsField.setText(TagText.removeTag(tagsField.getText().toString(), tag)));
            tagChips.addView(chip);
        }
        final float density = getResources().getDisplayMetrics().density;
        final GradientDrawable bg = new GradientDrawable();
        bg.setColor(themeColorOf(com.google.android.material.R.attr.colorPrimary));
        bg.setCornerRadius(10 * density);
        final ImageButton add = new ImageButton(requireContext());
        add.setBackground(bg);
        add.setImageResource(R.drawable.icon_add);
        add.setImageTintList(ColorStateList.valueOf(themeColorOf(com.google.android.material.R.attr.colorOnPrimary)));
        add.setScaleType(ImageView.ScaleType.CENTER);
        add.setContentDescription(getString(R.string.action_addTag));
        add.setOnClickListener(view -> showTagInput());
        final int size = Math.round(32 * density);
        tagChips.addView(add, size, size);
    }

    /** Shows the tag box and the keyboard. The plus button in the chip row calls this. */
    private void showTagInput() {
        tagInput.setVisibility(View.VISIBLE);
        tagInput.post(() -> {
            tagInput.requestFocus();
            final InputMethodManager imm =
                    (InputMethodManager) requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(tagInput, InputMethodManager.SHOW_IMPLICIT);
            }
        });
    }

    private int themeColorOf(final int attr) {
        final android.util.TypedValue value = new android.util.TypedValue();
        requireContext().getTheme().resolveAttribute(attr, value, true);
        return value.data;
    }

    private void commitTagsWithSeparator() {
        if (TagText.hasSeparator(tagInput.getText().toString())) {
            commitTagInput();
        }
    }

    /** Turns the text in the tag box into tags, and clears the box. */
    private void commitTagInput() {
        if (tagInput == null) {
            return;
        }
        final String typed = tagInput.getText().toString();
        if (typed.trim().isEmpty()) {
            return;
        }
        String tags = tagsField.getText().toString();
        for (final String part : TagText.splitTags(typed)) {
            tags = TagText.addTag(tags, part);
        }
        tagInput.setText("");
        tagsField.setText(tags);
    }

    /** A watcher that runs one action after each change, and ignores the text itself. */
    private static TextWatcher afterEdit(final Runnable action) {
        return new TextWatcher() {
            @Override
            public void beforeTextChanged(final CharSequence s, final int start, final int count, final int after) {
            }

            @Override
            public void onTextChanged(final CharSequence s, final int start, final int before, final int count) {
            }

            @Override
            public void afterTextChanged(final Editable s) {
                action.run();
            }
        };
    }

    private TextWatcher fieldWatcher(final int index, final EditText field) {
        return new TextWatcher() {
            @Override
            public void beforeTextChanged(final CharSequence s, final int start, final int count, final int after) {
            }

            @Override
            public void onTextChanged(final CharSequence s, final int start, final int before, final int count) {
            }

            @Override
            public void afterTextChanged(final Editable s) {
                onFieldEdited(index, field);
            }
        };
    }

    private void onFieldEdited(final int index, final EditText field) {
        if (replaying || !editing) {
            return;
        }
        lastField = index;
        beforeUndoAll = null;
        histories[index].edited(field.getText().toString(), Math.max(0, field.getSelectionStart()),
                Math.max(0, field.getSelectionEnd()), SystemClock.uptimeMillis());
        updateUndoItems();
        scheduleDraft();
        if (index == FIELD_BODY) {
            scheduleStats();
        }
    }

    private void resetHistories() {
        histories[FIELD_TITLE].reset(titleField.getText().toString(), titleField.length(), titleField.length());
        histories[FIELD_TAGS].reset(tagsField.getText().toString(), tagsField.length(), tagsField.length());
        histories[FIELD_BODY].reset(bodyField.getText().toString(), bodyField.length(), bodyField.length());
        lastField = FIELD_BODY;
        updateUndoItems();
    }

    private void updateUndoItems() {
        if (toolbar == null || histories == null) {
            return;
        }
        final Menu menu = toolbar.getMenu();
        final MenuItem undo = menu.findItem(R.id.action_undo);
        final MenuItem redo = menu.findItem(R.id.action_redo);
        if (undo != null) {
            undo.setEnabled(histories[lastField].canUndo());
        }
        if (redo != null) {
            redo.setEnabled(histories[lastField].canRedo());
        }
        final MenuItem undoAll = menu.findItem(R.id.action_undoAll);
        if (undoAll != null) {
            undoAll.setEnabled(editStart != null && (histories[FIELD_TITLE].canUndo()
                    || histories[FIELD_TAGS].canUndo() || histories[FIELD_BODY].canUndo()));
        }
        final MenuItem redoAll = menu.findItem(R.id.action_redoAll);
        if (redoAll != null) {
            redoAll.setEnabled(beforeUndoAll != null);
        }
    }

    private void undoEdit() {
        if (histories != null) {
            applyHistory(histories[lastField].undo());
        }
    }

    private void redoEdit() {
        if (histories != null) {
            applyHistory(histories[lastField].redo());
        }
    }

    /** Asks first, since every change made after editing started is dropped. */
    private void confirmUndoAll() {
        if (editStart == null || !editing) {
            return;
        }
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.undoAll_title)
                .setMessage(R.string.undoAll_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_undoAll, (dialog, which) -> undoAll())
                .show();
    }

    /** Puts the title, tags and body back to how they were when editing started. */
    private void undoAll() {
        if (editStart == null || !editing) {
            return;
        }
        final String[] now = currentTexts();
        if (Arrays.equals(now, editStart)) {
            return;
        }
        beforeUndoAll = now;
        setTexts(editStart);
    }

    /** Brings back what the last undo all removed, until the user types again. */
    private void redoAll() {
        if (beforeUndoAll == null || !editing) {
            return;
        }
        final String[] before = beforeUndoAll;
        beforeUndoAll = null;
        setTexts(before);
    }

    /** Sets all three fields as one change. The per-field undo starts again from the new text. */
    private void setTexts(final String[] texts) {
        replaying = true;
        titleField.setText(texts[FIELD_TITLE]);
        tagsField.setText(texts[FIELD_TAGS]);
        bodyField.setText(texts[FIELD_BODY]);
        replaying = false;
        resetHistories();
        updateStats();
        scheduleDraft();
    }

    private String[] currentTexts() {
        return new String[]{
                titleField.getText().toString(),
                tagsField.getText().toString(),
                bodyField.getText().toString()};
    }

    private void applyHistory(final TextHistory.State state) {
        if (state == null) {
            return;
        }
        final EditText field = fieldAt(lastField);
        replaying = true;
        field.setText(state.text);
        replaying = false;
        final int length = state.text.length();
        field.setSelection(clamp(state.selectionStart, length), clamp(state.selectionEnd, length));
        updateUndoItems();
        updateStats();
        scheduleDraft();
    }

    private EditText fieldAt(final int index) {
        switch (index) {
            case FIELD_TITLE:
                return titleField;
            case FIELD_TAGS:
                return tagsField;
            default:
                return bodyField;
        }
    }

    private static int clamp(final int value, final int length) {
        return Math.max(0, Math.min(value, length));
    }

    private void scheduleDraft() {
        if (fileMode) {
            return;
        }
        handler.removeCallbacks(autosave);
        handler.postDelayed(autosave, DRAFT_DELAY_MS);
    }

    /**
     * Writes the unsaved text as a sealed draft, or removes the draft when the text matches the saved
     * note. Writes go through one queue, so an older write never replaces a newer one.
     */
    private void saveDraftNow() {
        handler.removeCallbacks(autosave);
        final App.Session session = App.session();
        if (!editing || fileMode || session == null || getContext() == null) {
            return;
        }
        final String title = titleField.getText().toString();
        final String tags = tagsField.getText().toString();
        final String body = bodyField.getText().toString();
        final boolean changed = isChanged();
        if (changed && body.getBytes(StandardCharsets.UTF_8).length > VaultSession.MAX_NOTE_BYTES) {
            return;
        }
        final long id = noteId;
        final String name = DraftStore.nameFor(session.file.getPath(), id);
        final File dir = draftDir();
        Tasks.io(() -> {
            final DraftStore store = new DraftStore(dir);
            try {
                if (changed) {
                    store.save(name, session.vault.sealDraft(new Draft(id, title, tags, body).encode()));
                } else {
                    store.delete(name);
                }
                Tasks.ui(() -> draftWarned = false);
            } catch (IOException | VaultException e) {
                // A draft is only a copy. The text stays on screen, and the next change tries again.
                Tasks.ui(this::draftFailed);
            }
        });
    }

    /** Looks for a draft of this note and offers to restore it. Runs each time editing starts. */
    private void offerDraft() {
        final App.Session session = App.session();
        if (fileMode || session == null || getContext() == null) {
            return;
        }
        final long id = noteId;
        final String name = DraftStore.nameFor(session.file.getPath(), id);
        final File dir = draftDir();
        Tasks.io(() -> {
            final DraftStore store = new DraftStore(dir);
            Draft found = null;
            try {
                final byte[] sealed = store.load(name);
                if (sealed != null) {
                    found = Draft.decode(session.vault.openDraft(sealed));
                }
            } catch (IOException | VaultException e) {
                store.delete(name);
            }
            final Draft result = found;
            Tasks.ui(() -> {
                if (isAdded() && editing && noteId == id && result != null) {
                    showDraftDialog(result);
                }
            });
        });
    }

    private void showDraftDialog(final Draft draft) {
        if (draft.title.equals(titleField.getText().toString())
                && draft.tags.equals(tagsField.getText().toString())
                && draft.body.equals(bodyField.getText().toString())) {
            return;
        }
        new AlertDialog.Builder(requireContext())
                .setMessage(R.string.dialog_restoreDraft)
                .setCancelable(false)
                .setPositiveButton(R.string.action_restoreDraft, (dialog, which) -> applyDraft(draft))
                .setNegativeButton(R.string.action_discardDraft, (dialog, which) -> discardDrafts(noteId))
                .show();
    }

    /** Puts the draft's text in the fields as edits, so that undo can return to the saved note. */
    private void applyDraft(final Draft draft) {
        if (!editing) {
            return;
        }
        titleField.setText(draft.title);
        tagsField.setText(draft.tags);
        bodyField.setText(draft.body);
        updateStats();
        scheduleDraft();
    }

    private void discardDrafts(final long... ids) {
        final App.Session session = App.session();
        if (session == null || getContext() == null) {
            return;
        }
        handler.removeCallbacks(autosave);
        final String[] names = new String[ids.length];
        for (int i = 0; i < ids.length; i++) {
            names[i] = DraftStore.nameFor(session.file.getPath(), ids[i]);
        }
        final File dir = draftDir();
        Tasks.io(() -> {
            final DraftStore store = new DraftStore(dir);
            for (String name : names) {
                store.delete(name);
            }
        });
    }

    /** Shows the warning once. The next draft that is written clears it. */
    private void draftFailed() {
        if (draftWarned || !isAdded()) {
            return;
        }
        draftWarned = true;
        toast(R.string.toast_draftFailed);
    }

    /** Drafts are kept in the no-backup folder, so they are not copied to a cloud backup. */
    private File draftDir() {
        return DraftStore.dirUnder(requireContext().getNoBackupFilesDir());
    }

    private void toast(final int message) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
    }

    private static String nullToEmpty(final String s) {
        return s == null ? "" : s;
    }
}
