# Notice

CryptCage is a modified version of NoteCrypt Pro, by Ludovico de Nittis. The original is under the GNU General Public License, version 3 or later, and so is CryptCage. The full text is in the LICENSE file.

The original source files had no copyright headers. Each Java file now has a short one. Files changed from the original name the original author and the modifier. Files added for CryptCage name their author.

## Changes

These are the changes hidefbi made in 2026, from the first import in this repo. It's not a line-by-line history. The git log has that.

- Renamed to CryptCage, and the package is `com.cryptcage`.
- New vault format: encrypted blocks with two header slots. The old single-file format isn't read.
- A vault can hold up to 1 GiB. Note bodies and files load only when opened, and the list comes from an index.
- Saves write only changed records. The file is compacted when enough space is unused.
- Changing the password rewrites the file header.
- Screens redone with Material 3, and layouts that adapt to the screen width.
- New start screen with cards: the latest database, an expandable list of saved databases, a field for a new one, and file import.
- Sand palette added next to blue. Olive is the default now. All palettes work with light, dark and system modes.
- New launcher icon, a blue CC mark. PNG only, no adaptive or monochrome version.
- The note list's bottom bar is gone. A menu above the round button has add note, import and export all. Settings is top right.
- Screenshot mode in Settings, off by default.
- Any supported file type can be imported, from the start screen or inside a vault.
- Unused code, contributor names and developer links are removed. License and copyright notices are kept.
- A long press on a note opens a menu: select, export, copy, read-only and delete. Drag to reorder. Read-only notes can't be changed, starred or deleted.
- Editor preview for a small part of Markdown: headings, bold, italic, underline, strikethrough, inline code, code blocks, lists, quotes and dividers. The preview isn't saved. Links show as plain text.
- A format bar at the bottom sets bold, italic, underline, strikethrough, and left or right alignment. The marks are hidden, so you see the style as you edit. Underline is `++text++`, strikethrough is `~~text~~`, and right alignment is a `:right ` prefix on the line. A second tap removes the style.
- Focus mode hides the toolbar and tags while editing. A small button at the top right turns it off.
- Character and line counts, plus line numbers. Line numbers hide above 20,000 lines.
- Undo and redo. Undo all goes back to the title, tags and body from when editing started, after a confirmation. Redo all brings them back until the next key press. Unsaved text is a draft sealed with the vault key, offered again when the note opens. Drafts save half a second after a change, and locking saves the current draft first. A note body can be at most 8 MB when written. KeePass files (.kdbx) can be stored as files.
- Settings grouped into appearance, security and about. The clipboard timeout is set in hours, minutes and seconds. The master password changes from Settings, and the current one is asked first. After a change, the PIN and biometric copies of that database are removed, because they hold the old password.
- The vault locks after the security idle time passes with no touch or key press. Default 5 minutes. "Never" turns it off. It replaces the fixed one-minute lock on background. The screen-off lock is unchanged.
- The password dialog has a strength meter. The accept or reject rule didn't change.
- A 4 to 8 digit PIN can unlock a database in place of the master password, on Android 6.0 and later. Each database keeps its own copy of the master password, wrapped with a non-exportable Keystore key. Five wrong PINs remove the PIN and the copies, not the databases.
- Fingerprint or face unlock. Each database keeps its own copy of the master password, encrypted with a Keystore key that needs a biometric check for every use. Turning it off removes the copies and the key. A new fingerprint enrollment invalidates the key on Android 7 and later.
- Export writes a plain ZIP, an AES-256 encrypted ZIP, or a plain 7z archive. The encrypted ZIP uses zip4j, with entries named by number and the real names in an encrypted manifest. The 7z archive uses Apache Commons Compress and xz, and it's offered from Android 8.0. An encrypted 7z isn't written yet.
- The About page replaces the toast. It shows the version, a donation card with BTC, ETH and XMR addresses, and three links: updates, source and issue tracker. The links open in the browser. The addresses match the ones KeePassPN uses. Donations don't unlock anything.
- Settings rows sit in cards under section titles, drawn by CardGroupDecoration.
- The unlocked screen has a header in the palette color, a search field, filter chips with counts, note cards with icon tiles, and a rounded floating button.
- Read-only entries no longer offer Copy (duplicate) or Copy to clipboard. They can still be viewed, shared and exported.
- The About screen uses the theme without an action bar, since it has its own toolbar.
- The status bar takes the top color of each screen. Before Android 15 that's the window color. From Android 15 it's painted over the bar. Layouts are padded for notches and cutouts. The editor shows tags as removable chips in a small box with a plus button on the right. The body sits in one rounded panel with line numbers inside. The Edit / Preview switch sits in the top bar. Counts sit above the format bar at the bottom.
- The unlocked toolbar only shows the settings icon. Sort and About are gone, and About opens from Settings. Alphabetical order is removed. Dragging still sets the manual order.
- Tests added for the storage format, compaction, password change and the vault session.
- Whole-vault backup from the note list menu. It's a byte-for-byte copy of the vault file, encrypted with the same master password. Restore it by importing and opening it with that password. The copy is checked by its SHA-256 digest before the app says it's saved. The code is in VaultBackup.
- Password rules: at least 12 characters, with no mixed-kinds rule and no 16-character exemption. Refused when it's a common word, or a common word with digits or symbols around it, or has a repeated character run, a counting run like 1234 or abcd, a keyboard row like qwer, or a repeated block. Export passwords follow the same rules. The word list is in PasswordPolicy.
- When a vault closes, the decrypted index and titles are dropped from memory, not only the keys.
- A release build without signing values builds an unsigned APK and warns. `-PrequireSigning=true` makes it fail instead.
- Export labels for the unencrypted formats say "not encrypted" in every language that has them.
- PDFs are decrypted in pieces when viewed. Pages bigger than about 8 million pixels are shown smaller.
- The store listing in fastlane/ (text, icon, screenshots) was written for CryptCage. The screenshots use made-up test data.

## Third-party libraries

Each library keeps its own license. The notice files are in each project's source.

- AndroidX (AppCompat, Preference, RecyclerView, Biometric): Apache License 2.0.
- Material Components for Android: Apache License 2.0.
- zip4j 2.11.5: Apache License 2.0.
- Apache Commons Compress 1.26.1: Apache License 2.0.
- XZ for Java 1.10: public domain.

## Dates

- Original work: NoteCrypt Pro, by Ludovico de Nittis.
- Changes by hidefbi: 2026. The headers and this notice are from 2026. The git history has the date of each change.
