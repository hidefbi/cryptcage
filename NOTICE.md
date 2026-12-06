# Notice

CryptCage is a modified version of NoteCrypt Pro, written by Ludovico de Nittis. The original program is distributed under the GNU General Public License, version 3 or later. CryptCage is distributed under the same license. The full text is in the LICENSE file.

The original source files had no copyright headers. Each Java file in this version now has a short header: files changed from the original name the original author and the modifier, and files added for CryptCage name their author.

## Changes

This list covers the changes made by hidefbi in 2026, from the first import in this repository. It is not a line-by-line history; the git log has that.

- The application is renamed to CryptCage, and the package name is now `com.cryptcage`.
- The vault file has a new format. The data is stored as encrypted blocks with two header slots. The old single-file format is no longer read.
- A vault can hold up to 1 GiB of content. Note bodies and attached files are read only when they are opened, and the note list is built from an index.
- Saves write only the changed records. When enough space is unused, the file is compacted.
- Changing the password rewrites the header of the file.
- Screens were redesigned with Material 3 and layouts that adapt to the screen width.
- The start screen was rebuilt as cards: the most recent database, an expandable list of the saved databases, the field for a new database, and file import.
- A second colour palette, Sand, was added next to the blue one. It works with the light, dark and system modes.
- New launcher icon: a blue CC mark. It is a set of PNG files, with no adaptive or monochrome version.
- The bottom bar of the note list was removed. A menu above the round button holds adding a note, importing a file and exporting all notes. Settings is in the top right.
- A screenshot mode was added to the settings. It is off by default, and when it is on, notes can be captured.
- Any supported file type can be imported, and files can be added from the start screen.
- Unused code, contributor names and developer links were removed. The license and copyright notices were kept.
- A long press on a note opens a menu with select, export, copy, read-only and delete. The list can be reordered by dragging, and a read-only note cannot be changed, starred or deleted.
- The editor has a preview for a small part of Markdown: headings, bold, italic, inline code, code blocks, lists, quotes and dividers. The preview is not saved, and links show as plain text.
- Focus mode hides the toolbar and the tags while you edit. A small button at the top right turns it off.
- The note editor shows a character and line count, and line numbers beside the text. The line numbers are hidden above 20,000 lines.
- The note editor has undo and redo. Undo all goes back to the title, tags and body from when editing started, after a confirmation, and redo all can bring them back until the next key press. Unsaved text is kept as a draft sealed with the vault key, and it is offered again when the note is opened. Drafts are saved half a second after a change, and a lock saves the current draft first. A note body can be at most 8 MB when it is written. KeePass databases (.kdbx) can be stored as files.
- Settings are grouped into appearance, security and about. The clipboard timeout is set as hours, minutes and seconds, and copied note text is cleared from the clipboard after that time. The master password can be changed from the settings. The current password is asked for first. After a change, the PIN and biometric copies of that database are removed, because they still hold the old password.
- The vault locks after the time set in the security settings passes with no touch or key press. The default is 5 minutes, and "Never" turns this lock off. It replaces the fixed one-minute lock that started when the app went to the background. The lock when the screen turns off is unchanged.
- The password dialog shows a strength meter while the password is typed. The accept or reject rule did not change.
- A PIN of 4 to 8 digits can unlock a database in place of its master password, on Android 6.0 and later. Each database keeps its own copy of the master password, wrapped with a non-exportable Keystore key. Five wrong PINs remove the PIN and the copies, not the databases.
- Biometric unlock can open a database with the fingerprint or face the device already has. Each database keeps its own copy of the master password, encrypted with a Keystore key that needs a biometric check for every use. Turning it off removes the copies and the key. A new fingerprint enrolment invalidates the key on Android 7 and later.
- Export can write a plain ZIP, an AES-256 encrypted ZIP, or a plain 7z archive. The encrypted ZIP uses zip4j. Its entries are named by number, and the real names are kept in an encrypted manifest. The 7z archive uses Apache Commons Compress and xz, and it is offered from Android 8.0. An encrypted 7z archive is not written yet.
- The About page replaces the toast. It shows the version, a donation card with BTC, ETH and XMR addresses, and three links: a check for updates, the source repository and the issue tracker. The links open in the browser. The addresses are the same ones KeePassPN uses, and donations do not unlock anything.
- The settings rows are grouped into cards under section titles. The cards are drawn by CardGroupDecoration.
- The olive palette is the default. The unlocked screen has a dark header with the vault name and a search field, filter chips for all items, notes and files with their counts, note cards with an icon tile, and a rounded floating button.
- A read-only entry no longer offers Copy (duplicate) or Copy to clipboard. It can still be viewed, shared and exported.
- The header of the unlocked screen uses the colour of the chosen palette instead of a fixed dark colour. The search field is a light card with an outline.
- The About screen uses the theme without an action bar, because it supplies its own toolbar.
- The status bar area takes the top colour of each screen, instead of the system colour. Before Android 15 this is the window colour, and from Android 15 it is painted over the bar. The layout is padded for notches and cutouts too. The note editor shows its tags as removable chips, and its body sits in one rounded panel with the line numbers inside. The counts and the Edit / Preview switch are in a bottom bar. The tags sit in a small box, and the plus button stays on the right.
- The unlocked screen's toolbar shows only the settings icon. The sort and About items are removed, and About opens from the settings. The alphabetical order is removed; a drag still sets the manual order.
- Test coverage was added for the storage format, compaction, password change and the vault session.
- A whole-vault backup can be saved from the note list menu. It is a byte-for-byte copy of the vault file, encrypted with the same master password, so it is restored by importing it and opening it with that password. The copy is checked by its SHA-256 digest before the message says it is saved. The code is in VaultBackup.
- The password rules were changed. Passwords are still at least 12 characters, but the mixed-kinds rule and the 16-character exemption are gone. A password is refused when it is a common word, or a common word with digits or symbols around it, or when it has a repeated character run, a counting run such as 1234 or abcd, a keyboard row such as qwer, or a block repeated over and over. The same rules apply to the export password. The word list is in PasswordPolicy.
- When a vault closes, the decrypted index and the titles are dropped from memory, not only the keys.
- A release build without the signing values builds an unsigned APK and warns about it. `-PrequireSigning=true` makes it fail instead.
- The export labels for the unencrypted formats say "not encrypted" in every language that has them.
- PDF files are decrypted in pieces when they are viewed. Pages larger than about 8 million pixels are shown smaller.
- The store listing in fastlane/ (text, icon and screenshots) was written for CryptCage. The screenshots use made-up test data.

## Third-party libraries

These are the libraries the app is built with. Each one keeps its own license, and the notice files are in the source of each project.

- AndroidX (AppCompat, Preference, RecyclerView, Biometric): Apache License 2.0.
- Material Components for Android: Apache License 2.0.
- zip4j 2.11.5: Apache License 2.0.
- Apache Commons Compress 1.26.1: Apache License 2.0.
- XZ for Java 1.10: public domain.

## Dates

- Original work: NoteCrypt Pro, by Ludovico de Nittis.
- Changes by hidefbi: 2026 (headers and this notice); the git history has the date of each change.
