# Security notes

This file describes how CryptCage protects a database and what it does not protect against.

## What is stored

A database is one file in the app's private storage. It holds the notes (title, body, tags, the starred and read-only flags, and the manual order), the files added to them, and an index of both. Drafts of unsaved edits are kept in a folder next to it, sealed with the database key. Nothing else is written to disk, and no file holds a readable copy of the password.

## File format (version 3)

| Offset | Size | Content |
|---|---|---|
| 0 | 4 | ASCII `CC3` and a zero byte |
| 4 | 1 | format version, `3` |
| 5 | 16 | random file id |
| 21 | 4 | PBKDF2 iteration count, big endian |
| 25 | 32 | random salt |
| 57 | 60 | data key, wrapped with AES-256-GCM (nonce, key, tag) |
| 128 | 64 | header slot A |
| 192 | 64 | header slot B |
| 256 | rest | records, each one encrypted with AES-256-GCM |

The wrapping key is PBKDF2-HMAC-SHA256 of the password with the salt and the iteration count. The data key is what encrypts the records. Records are stored in blocks of up to 4 MB of plaintext, each with its own random nonce.

Each header slot says where the current index is and which generation it belongs to, and carries an HMAC-SHA256 over that. A save appends the new records, flushes them to disk, writes the other slot, and flushes again. When the file is opened, the valid slot with the higher generation is used. An interrupted save therefore leaves the previous state in place.

## Keys and passwords

The password is converted to UTF-8 bytes and run through PBKDF2 with HMAC-SHA256 for 600,000 iterations, which produces a 256-bit key. The PIN uses the same count now. A PIN set by an older version is moved to 600,000 the next time it unlocks. The key is kept in memory while the database is open. It is wiped when the database locks. The password itself is not kept after the key is derived.

New passwords and export passwords must have at least 12 characters. They are also refused when they are a common word, a common word with digits or symbols around it, or when they contain a repeated character run, a counting run such as 1234 or abcd, a keyboard row such as qwer, or a block repeated over and over. Existing passwords are not checked when they are used to open a database.

There is no recovery. A lost password means the notes cannot be read.

## Older formats

Databases from version 1.x, and the older single-file format (`NCP2`), are not read by this version. The app has no code to convert them.

## Writing and locking

Saves are described above. Compaction and a password change write a new file and then rename it over the old one, so they are all or nothing as well.

Each database has a generation number that goes up on every save. The newest number this device has seen for a database is kept in the app's own preferences, outside the database file. If a file comes back with an older number, the app refuses to open it. This stops someone from quietly putting an old copy back in place. Clearing the app's data, or moving the database to another device, starts that record again.

The database locks when no screen has been touched for the idle time set in the settings (5 minutes by default, or never). It also locks when the screen turns off, and when the last screen closes. Locking saves any pending change first, including the draft of a note that is being edited, and then wipes the key.

The app blocks screenshots and recent-apps previews on every screen unless Screenshot mode is turned on in the settings. Application data is excluded from system backups.

## Import and export

Export copies the file to a location the user picks. Every export is built in the app's cache first and removed afterwards. Leftover copies are deleted when the app starts.

Import copies a file the user picks into the private folder after checking that it starts with a database header. The app never scans shared storage.

Export formats:

- Plain ZIP and 7-Zip: no password.
- ZIP (encrypted): AES-256, with the file names replaced by numbers and the real names kept in an encrypted manifest.
- Encrypted copy (CryptCage file): a copy of the database file itself. It uses the same key settings, so it only opens in CryptCage.

## Saved copies

PIN and fingerprint unlock keep a copy of the master password for each database. A copy is removed when:

- the database is deleted,
- the master password is changed (the copies would hold the old one),
- PIN unlock is turned off, or the PIN is entered wrong five times (this removes the PIN copies only),
- a new fingerprint is enrolled. Android then drops the key, so the fingerprint copies cannot be read and are cleared.

## Key rounds

Databases are keyed with PBKDF2-HMAC-SHA256 at 600,000 rounds. A database made with fewer rounds is rekeyed the first time it opens with its password. That takes a second or two, once. If the rekey fails, the database is left as it was.

A memory-hard function such as Argon2id is the next step. It needs a new field in the file header and support for reading both formats, so it is not in this version.

## Known limits

- Anyone who knows the password can read the notes. Choose a long, unique password.
- While a database is open, its notes are in memory. A malicious program with full access to the device, or a rooted device, can read them. Lock the database when you step away.
- When a database closes, the decrypted index and the titles are dropped from memory. Java strings cannot be overwritten, though, so a password or note text that was shown on screen may stay in memory until the garbage collector reuses it.
- PIN and fingerprint unlock keep a copy of the master password on the device, wrapped by a key in the Android Keystore. Turn them off if you do not want that copy.
- A plain ZIP or 7z export has no password. Anyone who gets that file can read it.
- The encrypted ZIP uses AES-256, but its key comes from the password with a fixed 1000 rounds, which is far fewer than the database uses. A short password can be guessed from a copy of the file. Use a long one. The file names inside are hidden, but the number of entries and their sizes are not.
- Exports read each file into memory, and a single file can be up to 100 MB. Exporting several large files can use a lot of memory.
- Viewing a PDF writes a decrypted copy to the app cache for a moment. The copy is removed as soon as the file is open. Copies left behind by a crash are removed when the app starts.
- Deleting a database removes the file, but the flash storage underneath may keep the old bytes for a while. The app does not promise a secure erase.
- Accessibility services can read what is on the screen, including open notes.
- The clipboard is cleared after the set time only if it still holds the copy CryptCage made.
- The password dialog uses the system keyboard. Keyboards that learn words may store what you type.
- Key derivation takes about a second on a typical phone. That cost is what makes guessing expensive.

## Release signing

Release APKs are signed with the same key as version 2.3 and later. The SHA-256 fingerprint of that certificate is:

`2E:DE:A3:2F:04:6C:2B:BA:7F:DC:58:85:27:9E:A4:D1:4A:BE:6D:BE:CA:7D:E0:6D:39:38:8B:DF:5C:67:D6:E7`

To check a downloaded APK:

    apksigner verify --print-certs cryptcage.apk

The SHA-256 line has to match. A release build without the signing values still builds, but it warns that the APK is unsigned. Add `-PrequireSigning=true` to make that a failure.

## Reporting a problem

If you find a security problem, report it privately when you can instead of opening a public issue.
