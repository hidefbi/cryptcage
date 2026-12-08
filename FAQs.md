# CryptCage FAQs

Quick answers for the common questions. If something here is out of date, the app and the code win.

**What is CryptCage?**

An Android app that keeps your private notes and files in an encrypted database on your phone.

**What can it do?**

- Several databases, each with its own password.
- Notes with tags, stars and a manual order.
- Read-only entries. They can be viewed, not changed, starred or deleted.
- Files next to your notes.
- Search, and a tag filter.
- PIN, fingerprint or face unlock.
- Whole-database backup from the note list menu.
- Encryption is AES-256-GCM, so any change to the file is detected. The key comes from your password with PBKDF2-HMAC-SHA256 at 600,000 rounds and a random salt. Every save uses a new nonce.
- Saves are all or nothing. An interrupted save doesn't corrupt your notes.
- Auto lock after the idle time you pick (5 minutes by default, or never), and when the screen turns off.
- Screenshots are blocked unless you turn on Screenshot mode in Settings.

**What are the password rules?**

At least 12 characters. Common passwords and simple patterns, like repeats, runs like 1234 and keyboard rows, are refused. Old passwords still open.

**Can I change the password?**

Yes. Unlock the database, tap the three dots at the top right, pick the option to change the password, then type the new password twice and tap OK.

**Can I delete a database?**

Yes. It removes the file from the app. There are no other copies, so the notes can't be recovered.

**Where are my databases stored?**

In the app's private storage. Other apps can't read them, and CryptCage asks for no storage permission. To keep a copy somewhere else, use Export and pick the encrypted copy. That file only opens in CryptCage. To open a database kept somewhere else, use Import on the start screen.

**Can I share a note?**

Yes. Unlock the database, open the note, tap the three dots at the top right, then choose Share.

**Can I import files?**

Yes. Import a whole database file from the start screen. Inside an open database, "Import file" adds a file to it. Any supported type works. Text files stay as files. Copy the text into a note if you want it as a note.

**How do I mark a note as important?**

Open the note and tap the star at the top. It's now starred.

**Does it support Markdown?**

A little. The format bar above the text sets bold, italic, underline and strikethrough, and left or right alignment. Select text and tap a button. Tap it again on the same text to remove it. The text shows its style while you edit, and the marks stay visible in a light color. You can also type the marks yourself: `**bold**`, `*italic*`, `++underline++`, `~~strike~~`, and `:right ` at the start of a line to right-align it. The preview also shows headings, inline code, code blocks, lists, quotes and dividers. Links show only their text. The note itself stays plain text, and the preview isn't saved.

**What are tags for?**

To find notes fast. Tag a note "software", then pick that tag in the tag filter to see every note with it.

**How do I back up?**

Open the note list and choose "Back up database". It copies the database file, still encrypted with the same password, and checks the copy before it says the backup is saved. It's safe to keep in cloud storage. You can also use Export and pick "Encrypted copy (CryptCage file)".

**What are the export options?**

- Plain ZIP and 7-Zip have no password. Anyone who gets the file can read it.
- ZIP (encrypted) uses AES-256 and hides the file names. Open it with 7-Zip or another tool that supports AES ZIP. Use a long password, because this format is much easier to guess than the CryptCage file.
- Encrypted copy (CryptCage file) is the safest. It only opens in CryptCage.

**I'm getting a new phone. Can I move my notes?**

Yes. Export an encrypted copy on the old phone, move the file over, import it on the start screen, and open it with the same password.

**I forgot my password. Can I get my notes back?**

No. Lost passwords can't be recovered. Keep it somewhere safe, like a password manager.

**Will my old databases open?**

Not always. This version can't open 1.x databases or the old NCP2 format. If you have one, keep an older app that can open it, and ask in the issue tracker before you update. Current databases open with the same password.

**Can anyone read my notes?**

No. They stay on your phone, encrypted with your password. The exception is if that password is leaked or handed to someone.

**Is there an iOS or PC version?**

No. Android only.

**Does it cost anything?**

No. It's open source with no ads and no in-app purchases.

**Does the developer collect anything?**

No. See the [privacy policy](Privacy.md).

**The app crashed. How do I report it?**

Open an issue in the tracker of the repo you got CryptCage from. A logcat helps a lot.

**How do I contact the developer?**

Use the issue tracker of the repo you got CryptCage from.
