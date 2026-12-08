# CryptCage

CryptCage keeps your notes and files in one encrypted vault file on your Android phone. You open it with a master password, or with a PIN or your fingerprint if you turn those on.

No network access and no account. Nothing leaves your phone unless you export it.

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.jpg" alt="The unlocked note list" width="280">
</p>

## What it does

- Notes with a title, tags and a body. Star the ones you care about.
- Files next to your notes. Text, PDF, `.ovpn` and `.conf` files get their own icon.
- Filter by all items, notes or files, or by tag. Search checks titles and bodies.
- Read-only entries. You can open them, but not edit, star, copy or delete them.
- Drag entries into your own order.
- Editor with undo, redo and undo all, line numbers, a character count, focus mode and a little Markdown preview. Unsaved text is kept as an encrypted draft.
- A format bar at the bottom for bold, italic, underline, strikethrough, and left or right alignment. The marks are hidden, so you see the style as you edit.
- Several vaults, each with its own password. Change the password in Settings.
- Unlock with a 4 to 8 digit PIN, or with the fingerprint or face your phone already uses.
- Auto lock after a set idle time (5 minutes by default, or never), and when the screen turns off.
- Copied text is cleared from the clipboard after a set time.
- Screenshots and recent-apps previews are blocked. You can allow them in Settings.
- Export as a plain ZIP, a plain 7z, an AES encrypted ZIP, or an encrypted CryptCage file. Use the CryptCage file when you can.
- Back up the whole vault from the note list menu. The backup is encrypted with the same password.
- Light, dark or system theme, with blue, sand or olive colors.

## Security

Each vault is one file, encrypted with AES-256-GCM. The key comes from your password with PBKDF2-HMAC-SHA256 at 600,000 rounds. Each save uses a new random nonce, and it only replaces the old file once the new one is written.

PIN and fingerprint unlock keep a copy of the master password, wrapped with a key in the Android Keystore that can't be exported. Changing the master password removes those copies.

If you forget the master password, your data can't be recovered. More detail is in [SECURITY.md](SECURITY.md).

## Requirements

- Android 5.0 (API 21) or later.
- Vaults from 1.x and the old NCP2 format won't open in this version.

## Building

You need JDK 17 and the Android SDK command-line tools.

```
./gradlew assembleDebug
```

The APK ends up in `app/build/outputs/apk/debug/`. [BUILD.md](BUILD.md) has the full steps.

## License

CryptCage is free software under the GNU General Public License, version 3 or later. See [LICENSE](LICENSE).

It's based on NoteCrypt Pro. [NOTICE.md](NOTICE.md) lists the changes and the original copyright notices.
