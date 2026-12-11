/*
 * Copyright (C) 2026 hidefbi
 * Part of CryptCage, which is based on NoteCrypt Pro (see NOTICE.md).
 * Distributed under the GNU General Public License, version 3 or later.
 * See the LICENSE file in the project root.
 */
package com.cryptcage.ui;

import android.content.Context;
import android.view.inputmethod.InputMethodManager;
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
import android.text.SpannableStringBuilder;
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
import android.widget.LinearLayout;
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
import com.cryptcage.utils.MarkdownParser;
import com.cryptcage.utils.MarkdownParser.Mark;
import com.cryptcage.utils.MarkupEdit;
import com.cryptcage.utils.RichEdit;
import com.cryptcage.utils.RichText;
import com.cryptcage.utils.TagText;
import com.cryptcage.utils.TextHistory;
import com.cryptcage.utils.TextStats;
import com.cryptcage.utils.VaultException;
import com.cryptcage.utils.VaultSession;
import com.cryptcage.R;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.chip.Chip;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class NoteFragment extends Fragment {

    public interface Listener {
        void onNoteChanged(long noteId);

        void onNoteSaved(long noteId);

        void onNoteRemoved();

        void onExportNote(long noteId);
    }

    private static final String ARG_NOTE = "note_id";
    private static final String ARG_TWO_PANE = "two_pane";
    private static final String STATE_EDITING = "editing";
    private static final String STATE_TITLE = "title";
    private static final String STATE_TAGS = "tags";
    private static final String STATE_BODY = "body";
    private static final String STATE_RICH = "rich";

    private long noteId;
    private boolean twoPane;
    private boolean editing;
    private boolean fileMode;
    private boolean canEdit;
    private boolean canView;
    private boolean starred;
    private boolean readOnly;
    private byte[] originalData;
    private String originalTitle = "";
    private String originalTags = "";
    private String originalBody = "";
    private boolean loaded;
    private boolean loading;
    private Bundle pendingRestore;

    private static final int FIELD_TITLE = 0;
    private static final int FIELD_TAGS = 1;
    private static final int FIELD_BODY = 2;
    private static final long DRAFT_DELAY_MS = 500;
    private static final long STATS_DELAY_MS = 150;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable autosave = this::saveDraftNow;
    private final Runnable flushDraft = this::saveDraftNow;
    private boolean draftWarned;
    private TextHistory[] histories;
    private int lastField = FIELD_BODY;
    private boolean replaying;
    private String[] editStart;
    private String[] beforeUndoAll;
    private LineNumberGutter bodyGutter;
    private TextView statsView;
    private boolean focusMode;
    private View focusBar;
    private boolean previewing;
    private RichEdit rich;
    private RichText originalRich;
    private RichText editStartRich;
    private RichText beforeUndoAllRich;
    private boolean richStored;
    private View bodyRow;
    private TextView previewView;
    private View bottomBar;
    private View formatBar;
    private View alignLeft;
    private View alignRight;
    private MaterialButtonToggleGroup viewToggle;
    private final Runnable refreshStats = this::updateStats;

    private static final class Loaded {
        boolean fileMode;
        boolean canEdit;
        boolean canView;
        boolean starred;
        boolean readOnly;
        byte[] data;
        RichText richBody;
        boolean richStored;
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
    private LinearLayout tagChips;
    private AutoCompleteTextView tagInput;
    private TextInputEditText bodyField;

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
        view.findViewById(R.id.tag_add).setOnClickListener(v -> showTagInput());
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
        formatBar = view.findViewById(R.id.format_bar);
        view.findViewById(R.id.fmt_bold).setOnClickListener(v -> wrapSelection(Mark.BOLD));
        view.findViewById(R.id.fmt_italic).setOnClickListener(v -> wrapSelection(Mark.ITALIC));
        view.findViewById(R.id.fmt_underline).setOnClickListener(v -> wrapSelection(Mark.UNDERLINE));
        view.findViewById(R.id.fmt_strike).setOnClickListener(v -> wrapSelection(Mark.STRIKE));
        alignLeft = view.findViewById(R.id.fmt_align_left);
        alignRight = view.findViewById(R.id.fmt_align_right);
        alignLeft.setOnClickListener(v -> alignSelection(false));
        alignRight.setOnClickListener(v -> alignSelection(true));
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
        bodyField.addTextChangedListener(afterEdit(this::refreshAlign));
        bodyField.addTextChangedListener(markupWatcher());
        bodyField.setOnClickListener(v -> refreshAlign());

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
        viewToggle = (MaterialButtonToggleGroup) toolbar.getMenu().findItem(R.id.action_view_mode).getActionView();
        viewToggle.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                setPreview(checkedId == R.id.view_preview);
            }
        });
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

    private void showLoading() {
        loadingView.setVisibility(View.VISIBLE);
        readGroup.setVisibility(View.GONE);
        editGroup.setVisibility(View.GONE);
    }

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
        originalBody = in.richBody == null ? in.body : in.richBody.text();
        originalRich = in.richBody;
        richStored = in.richStored;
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
        loadBody(restoredModel(state.getByteArray(STATE_RICH)), state.getString(STATE_BODY, ""));
    }

    @Override
    public void onSaveInstanceState(final Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_EDITING, editing);
        if (editing) {
            outState.putString(STATE_TITLE, titleField.getText().toString());
            outState.putString(STATE_TAGS, tagsField.getText().toString());
            outState.putString(STATE_BODY, bodyField.getText().toString());
            if (rich != null) {
                outState.putByteArray(STATE_RICH, richBytes());
            }
        }
    }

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
                in.richBody = session.vault.richBody(id);
                in.richStored = session.vault.richStored(id);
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
        bodyView.setText(originalRich != null && canView ? styled(originalRich) : body);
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
        loadBody(bodyModelForEdit(), originalBody);
        replaying = false;
        editStart = currentTexts();
        editStartRich = snapshot();
        beforeUndoAll = null;
        beforeUndoAllRich = null;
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
        menu.findItem(R.id.action_view_mode).setVisible(editing);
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
                || !originalBody.equals(bodyField.getText().toString())
                || (rich != null && !sameRich(rich.text(), originalRich == null ? RichText.plain(originalBody) : originalRich));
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
            saveNote(session, title, tagsField.getText().toString());
        }
    }

    private void saveNote(final App.Session session, final String title, final String tags) {
        final boolean asRich = rich != null && (richStored || rich.text().styled());
        if (asRich && !session.vault.richVault()) {
            confirmFormatUpgrade(() -> storeNote(session, title, tags, true));
            return;
        }
        storeNote(session, title, tags, asRich);
    }

    private void storeNote(final App.Session session, final String title, final String tags, final boolean asRich) {
        final String body = asRich ? null : rich == null
                ? bodyField.getText().toString() : rich.text().toMarkdown();
        if (body != null && body.getBytes(StandardCharsets.UTF_8).length > VaultSession.MAX_NOTE_BYTES) {
            toast(R.string.toast_noteTooLarge);
            return;
        }
        final RichText model = asRich ? rich.text() : null;
        final long previous = noteId;
        final long id;
        try {
            if (noteId < 0) {
                id = asRich ? session.vault.addRich(title, model, tags) : session.vault.addNote(title, body, tags);
            } else {
                if (asRich) {
                    session.vault.updateRich(noteId, title, model, tags);
                } else {
                    session.vault.updateNote(noteId, title, body, tags);
                }
                id = noteId;
            }
        } catch (VaultException e) {
            toast(VaultMessages.messageFor(e.getReason()));
            return;
        }
        noteId = id;
        richStored = asRich;
        originalTitle = title;
        originalTags = tags;
        originalBody = rich == null ? body : rich.text().text();
        originalRich = snapshot();
        discardDrafts(previous, id);
        finishSaved(id);
    }

    private void confirmFormatUpgrade(final Runnable proceed) {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.dialog_formatUpgrade_title)
                .setMessage(R.string.dialog_formatUpgrade_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_save, (dialog, which) -> proceed.run())
                .show();
    }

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

    private void wrapSelection(final Mark mark) {
        if (rich != null) {
            toggleRich(richBit(mark));
            return;
        }
        final Editable text = bodyField.getText();
        final int lo = Math.max(0, Math.min(bodyField.getSelectionStart(), bodyField.getSelectionEnd()));
        final int hi = Math.max(0, Math.max(bodyField.getSelectionStart(), bodyField.getSelectionEnd()));
        final MarkupEdit.Plan plan = MarkupEdit.plan(text.toString(), lo, hi, mark);
        for (final MarkupEdit.Edit edit : plan.edits) {
            text.replace(edit.at, edit.at + edit.remove, edit.insert);
        }
        bodyField.setSelection(plan.selFrom, plan.selTo);
    }

    private TextWatcher markupWatcher() {
        return new TextWatcher() {
            private int changedStart;
            private int changedEnd;

            @Override
            public void beforeTextChanged(final CharSequence s, final int start, final int count, final int after) {
            }

            @Override
            public void onTextChanged(final CharSequence s, final int start, final int before, final int count) {
                changedStart = start;
                changedEnd = start + count;
                if (rich != null && !replaying) {
                    rich.input(start, start + before, s.subSequence(start, start + count));
                }
            }

            @Override
            public void afterTextChanged(final Editable s) {
                if (rich == null) {
                    MarkupText.restyle(s, changedStart, changedEnd);
                } else if (!replaying) {
                    RichSpans.apply(s, rich.text(), changedStart, changedEnd);
                }
            }
        };
    }

    private void loadBody(final RichText model, final String plain) {
        final boolean was = replaying;
        replaying = true;
        rich = model == null ? null : new RichEdit(model);
        bodyField.setText(model == null ? plain : model.text());
        if (model != null) {
            RichSpans.apply(bodyField.getText(), model);
        }
        replaying = was;
    }

    private RichText bodyModelForEdit() {
        if (fileMode) {
            return null;
        }
        if (noteId < 0) {
            return RichText.plain(originalBody);
        }
        return originalRich == null ? null : originalRich.copy();
    }

    private RichText snapshot() {
        return rich == null ? null : rich.text().copy();
    }

    private RichText currentRich() {
        return rich == null ? null : rich.text();
    }

    private static boolean sameRich(final RichText a, final RichText b) {
        return a == null ? b == null : b != null && a.same(b);
    }

    private static RichText restoredModel(final byte[] raw) {
        if (raw == null) {
            return null;
        }
        try {
            return RichText.decode(raw);
        } catch (IOException e) {
            return null;
        }
    }

    private byte[] richBytes() {
        try {
            return rich.text().encode();
        } catch (IOException e) {
            return null;
        }
    }

    private CharSequence styled(final RichText model) {
        final SpannableStringBuilder out = new SpannableStringBuilder(model.text());
        RichSpans.apply(out, model);
        return out;
    }

    private static int richBit(final Mark mark) {
        switch (mark) {
            case BOLD:
                return RichText.BOLD;
            case ITALIC:
                return RichText.ITALIC;
            case UNDERLINE:
                return RichText.UNDERLINE;
            default:
                return RichText.STRIKE;
        }
    }

    private void toggleRich(final int bit) {
        final int lo = Math.max(0, Math.min(bodyField.getSelectionStart(), bodyField.getSelectionEnd()));
        final int hi = Math.max(0, Math.max(bodyField.getSelectionStart(), bodyField.getSelectionEnd()));
        rich.toggle(lo, hi, bit);
        if (lo < hi) {
            RichSpans.apply(bodyField.getText(), rich.text(), lo, hi);
        }
        onFieldEdited(FIELD_BODY, bodyField);
    }

    private void alignRich(final boolean right) {
        final int lo = Math.max(0, Math.min(bodyField.getSelectionStart(), bodyField.getSelectionEnd()));
        final int hi = Math.max(0, Math.max(bodyField.getSelectionStart(), bodyField.getSelectionEnd()));
        rich.align(lo, hi, right);
        RichSpans.apply(bodyField.getText(), rich.text(), lo, hi);
        onFieldEdited(FIELD_BODY, bodyField);
        refreshAlign();
    }

    private void alignSelection(final boolean right) {
        if (rich != null) {
            alignRich(right);
            return;
        }
        final Editable text = bodyField.getText();
        final String all = text.toString();
        final int lo = Math.min(bodyField.getSelectionStart(), bodyField.getSelectionEnd());
        final int hi = Math.max(bodyField.getSelectionStart(), bodyField.getSelectionEnd());
        final int from = all.lastIndexOf('\n', lo - 1) + 1;
        int to = all.indexOf('\n', hi);
        if (to < 0) {
            to = all.length();
        }
        final StringBuilder out = new StringBuilder();
        for (final String line : all.substring(from, to).split("\n", -1)) {
            final String body = line.startsWith(MarkdownParser.RIGHT)
                    ? line.substring(MarkdownParser.RIGHT.length()) : line;
            if (right && !body.trim().isEmpty()) {
                out.append(MarkdownParser.RIGHT);
            }
            out.append(body).append('\n');
        }
        out.setLength(out.length() - 1);
        if (out.toString().equals(all.substring(from, to))) {
            return;
        }
        text.replace(from, to, out);
        bodyField.setSelection(from + out.length());
    }

    private void refreshAlign() {
        if (rich != null) {
            final RichText model = rich.text();
            final String plain = model.text();
            final int at = clamp(Math.min(bodyField.getSelectionStart(), bodyField.getSelectionEnd()), plain.length());
            final int line = plain.lastIndexOf('\n', at - 1) + 1;
            final boolean right = line < plain.length() && plain.charAt(line) != '\n'
                    && (model.style(line) & RichText.RIGHT) != 0;
            alignRight.setActivated(right);
            alignLeft.setActivated(!right);
            return;
        }
        final String all = bodyField.getText().toString();
        final int at = Math.min(bodyField.getSelectionStart(), bodyField.getSelectionEnd());
        final int from = all.lastIndexOf('\n', at - 1) + 1;
        final boolean right = all.startsWith(MarkdownParser.RIGHT, from);
        alignRight.setActivated(right);
        alignLeft.setActivated(!right);
    }

    private void applyBottomBars() {
        final boolean show = editing && !focusMode && !previewing;
        bottomBar.setVisibility(show ? View.VISIBLE : View.GONE);
        formatBar.setVisibility(show && !fileMode ? View.VISIBLE : View.GONE);
    }

    private void setPreview(final boolean on) {
        previewing = on && editing;
        if (previewing) {
            previewView.setText(MarkdownPreview.render(requireContext(),
                    rich == null ? bodyField.getText().toString() : rich.text().toMarkdown()));
        }
        updateToolbar();
    }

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
        applyBottomBars();
    }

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
        applyBottomBars();
    }

    private void scheduleStats() {
        handler.removeCallbacks(refreshStats);
        handler.postDelayed(refreshStats, STATS_DELAY_MS);
    }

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

    private static android.graphics.drawable.Drawable bodyPanelBackground(final android.content.Context context) {
        final android.util.TypedValue value = new android.util.TypedValue();
        context.getTheme().resolveAttribute(
                com.google.android.material.R.attr.colorSurfaceContainerLow, value, true);
        final android.graphics.drawable.GradientDrawable panel = new android.graphics.drawable.GradientDrawable();
        panel.setColor(value.data);
        panel.setCornerRadius(16 * context.getResources().getDisplayMetrics().density);
        return panel;
    }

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
            final LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            params.setMarginEnd(Math.round(6 * getResources().getDisplayMetrics().density));
            tagChips.addView(chip, params);
        }
    }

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

    private void commitTagsWithSeparator() {
        if (TagText.hasSeparator(tagInput.getText().toString())) {
            commitTagInput();
        }
    }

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
                Math.max(0, field.getSelectionEnd()), SystemClock.uptimeMillis(),
                index == FIELD_BODY ? snapshot() : null);
        updateUndoItems();
        scheduleDraft();
        if (index == FIELD_BODY) {
            scheduleStats();
        }
    }

    private void resetHistories() {
        histories[FIELD_TITLE].reset(titleField.getText().toString(), titleField.length(), titleField.length());
        histories[FIELD_TAGS].reset(tagsField.getText().toString(), tagsField.length(), tagsField.length());
        histories[FIELD_BODY].reset(bodyField.getText().toString(), bodyField.length(), bodyField.length(), snapshot());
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

    private void undoAll() {
        if (editStart == null || !editing) {
            return;
        }
        final String[] now = currentTexts();
        if (Arrays.equals(now, editStart) && sameRich(currentRich(), editStartRich)) {
            return;
        }
        beforeUndoAll = now;
        beforeUndoAllRich = snapshot();
        setTexts(editStart, editStartRich);
    }

    private void redoAll() {
        if (beforeUndoAll == null || !editing) {
            return;
        }
        final String[] before = beforeUndoAll;
        final RichText beforeRich = beforeUndoAllRich;
        beforeUndoAll = null;
        beforeUndoAllRich = null;
        setTexts(before, beforeRich);
    }

    private void setTexts(final String[] texts, final RichText model) {
        replaying = true;
        titleField.setText(texts[FIELD_TITLE]);
        tagsField.setText(texts[FIELD_TAGS]);
        loadBody(model == null ? null : model.copy(), texts[FIELD_BODY]);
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
        if (field == bodyField && rich != null) {
            rich = new RichEdit(state.rich == null ? RichText.plain(state.text) : state.rich.copy());
        }
        field.setText(state.text);
        if (field == bodyField && rich != null) {
            RichSpans.apply(bodyField.getText(), rich.text());
        }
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

    private void saveDraftNow() {
        handler.removeCallbacks(autosave);
        final App.Session session = App.session();
        if (!editing || fileMode || session == null || getContext() == null) {
            return;
        }
        final String title = titleField.getText().toString();
        final String tags = tagsField.getText().toString();
        final String body = bodyField.getText().toString();
        final RichText model = snapshot();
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
                    store.save(name, session.vault.sealDraft(
                            new Draft(id, title, tags, body, model == null ? null : model.encode()).encode()));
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
                && draft.body.equals(bodyField.getText().toString())
                && sameRich(draft.model(), currentRich())) {
            return;
        }
        new AlertDialog.Builder(requireContext())
                .setMessage(R.string.dialog_restoreDraft)
                .setCancelable(false)
                .setPositiveButton(R.string.action_restoreDraft, (dialog, which) -> applyDraft(draft))
                .setNegativeButton(R.string.action_discardDraft, (dialog, which) -> discardDrafts(noteId))
                .show();
    }

    private void applyDraft(final Draft draft) {
        if (!editing) {
            return;
        }
        titleField.setText(draft.title);
        tagsField.setText(draft.tags);
        RichText model = draft.model();
        if (model == null && rich != null) {
            model = RichText.plain(draft.body);
        }
        loadBody(model, draft.body);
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

    private void draftFailed() {
        if (draftWarned || !isAdded()) {
            return;
        }
        draftWarned = true;
        toast(R.string.toast_draftFailed);
    }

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
