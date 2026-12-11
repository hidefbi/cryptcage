# Security notes

How CryptCage protects a database, and what it doesn't cover.

## What's stored

A database is one file in the app's private storage. It holds the notes (title, body, tags, starred and read-only flags, and the manual order), the files added to them, and an index. Drafts of unsaved edits sit in a folder next to it, sealed with the database key. Nothing else goes to disk, and no file holds a readable copy of the password.

## File format (version 3 and 4)

| Offset | Size | Content |
|---|---|---|
| 0 | 4 | ASCII `CC3` and a zero byte |
| 4 | 1 | format version, `3`, or `4` once the database has formatted notes |
| 5 | 16 | random file id |
| 21 | 4 | PBKDF2 iteration count, big endian |
| 25 | 32 | random salt |
| 57 | 60 | data key, wrapped with AES-256-GCM (nonce, key, tag) |
| 128 | 64 | header slot A |
| 192 | 64 | header slot B |
| 256 | rest | records, each one encrypted with AES-256-GCM |

The wrapping key is PBKDF2-HMAC-SHA256 of the password, using the salt and the iteration count. The data key encrypts the records. Records are stored in blocks of up to 4 MB of plaintext, each with its own random nonce.

Formatted notes store a style for each character, so bold and italic can overlap. Plain notes stay the same.

Version 4 has the same layout. The first formatted save switches the database to 4. Older apps can't open it, and you can't switch back. Back up first.

Each header slot says where the current index is and which generation it belongs to, and it carries an HMAC-SHA256. A save appends the new records, flushes them, writes the other slot, and flushes again. On open, the valid slot with the higher generation wins. So an interrupted save leaves the old state in place.

## Keys and passwords

The password is turned into UTF-8 bytes and run through PBKDF2-HMAC-SHA256 for 600,000 iterations, which gives a 256-bit key. The PIN uses the same count. A PIN set by an older version moves to 600,000 the next time it unlocks. The key stays in memory while the database is open, and it's wiped when the database locks. The password itself isn't kept once the key is derived. The wrapping key also stays in memory while the database is open.

New and export passwords must be at least 12 characters. They're also refused if they're a common word, a common word with digits or symbols around it, or they have a repeated character run, a counting run like 1234 or abcd, a keyboard row like qwer, or a block repeated over and over. Existing passwords aren't checked when they're used to open a database.

There's no recovery. A lost password means the notes can't be read.

## Older formats

Version 1.x databases and the old single-file format (`NCP2`) aren't read by this version. The app has no code to convert them.

Version 4 databases open only in apps that know version 4. Other version numbers are refused.

## Saves and locking

A compaction or a password change writes a new file, then renames it over the old one. So those are all or nothing too.

Every database has a generation number that goes up on each save. The newest number this device has seen for a database is kept in the app's own preferences, outside the file. If an older number shows up, the app refuses to open it, so nobody can quietly put an old copy back. Clearing the app data or moving the database to another device starts that record over.

The database locks after the idle time in Settings (5 minutes by default, or never). It also locks when the screen turns off and when the last screen closes. Locking saves any pending change first, including the draft of a note being edited, and then wipes the key.

Screenshots and recent-apps previews are blocked on every screen unless Screenshot mode is on. App data is excluded from system backups.

## Import and export

Export copies the file to a place the user picks. Each export is built in the app cache first and deleted afterwards. Leftover copies are removed when the app starts.

Import copies a file the user picks into the private folder, after checking that it starts with a database header. The app never scans shared storage.

Export formats:

- Plain ZIP and 7-Zip: no password.
- ZIP (encrypted): AES-256. File names are replaced with numbers, and the real names are kept in an encrypted manifest.
- Encrypted copy (CryptCage file): a copy of the database file. It uses the same key settings, so it only opens in CryptCage.

## Saved copies

PIN and fingerprint unlock keep a copy of the master password for each database. A copy is removed when:

- the database is deleted,
- the master password changes (the copies would hold the old one),
- PIN unlock is turned off, or the PIN is entered wrong five times (only the PIN copies go),
- a new fingerprint is enrolled. Android drops the key, so the fingerprint copies can't be read and get cleared.

## Key rounds

Databases use PBKDF2-HMAC-SHA256 at 600,000 rounds. A database with fewer rounds is rekeyed the first time it opens with its password. That takes a second or two, once. If the rekey fails, the database stays as it was.

Argon2id is the next step. It needs a new header field and support for reading both formats, so it isn't in this version.

## Known limits

- Anyone who knows the password can read the notes. Use a long, unique one.
- While a database is open, its notes are in memory. Malware with full device access, or a rooted phone, can read them. Lock when you step away.
- When a database closes, the decrypted index and titles are dropped from memory. Java strings can't be overwritten, so a password or note text that was on screen may stay in memory until the garbage collector reuses it.
- PIN and fingerprint unlock keep a copy of the master password on the device, wrapped by a Keystore key. Turn them off if you don't want that copy.
- Plain ZIP and 7z exports have no password. Anyone with the file can read it.
- The encrypted ZIP uses AES-256, but its key comes from the password with a fixed 1000 rounds. That's far fewer than the database uses, so a short password can be guessed from a copy. The file names are hidden, but the number of entries and their sizes aren't.
- Exports read each file into memory, and one file can be up to 100 MB. Exporting several big files can use a lot of memory.
- Viewing a PDF writes a decrypted copy to the app cache for a moment. It's removed once the file is open. Copies left by a crash are removed at launch.
- Deleting a database removes the file, but the flash storage may keep the old bytes for a while. There's no secure erase.
- Accessibility services can read what's on screen, including open notes.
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
