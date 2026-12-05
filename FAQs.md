# CryptCage Frequently Asked Questions(FAQs).
This is a compilation of Frequently Asked Questions for CryptCage. This document will aid prospective and existing end-users of the software as a self-service guide in cases where the developer can't be reached. This document is subject to change and modifications at any time. Thus it'll be updated from time to time consequently to suit any new changes to the software as new developments would be implemented which might cause a discrepancy with this current document.

**What is CryptCage?**
- CryptCage is an Android software that helps you secure your supposedly private notes in an encrypted database.

**What are the features of CryptCage?**

CryptCage has quite a handful of features they include;

- Multiple database creation with different passwords.
- Create a new note.
- Tag filter
- Favorite note
- Drag entries into your own order.
- Read-only entries, so a note can be viewed but not changed, starred or deleted.
- Files kept next to your notes.
- Unlock with a PIN, or with your fingerprint or face.
- Back up the whole database from the note list menu.
- The database is encrypted with AES-256 in GCM mode, which also detects any change made to the file. The key is derived from your password with PBKDF2-HMAC-SHA256 (600,000 iterations) and a random salt. A new random nonce is used on every save.
- Saves are safe: a change only counts once it is fully written, so an interrupted save does not corrupt your notes.
- The app locks itself after the idle time you set in the settings (5 minutes by default, or never), and when the screen turns off. It blocks screenshots unless you turn on Screenshot mode in the settings.
- Note search.

**What are the rules for a password?**

- A new or changed password must have at least 12 characters. Common passwords and simple patterns, such as repeats, runs like 1234 and keyboard rows, are refused. Passwords accepted by older versions still open normally.

**Can I change my database password at a later time?**

- Yes, you can change the password of a database at any time. This is one of the features of CryptCage. To change the database password, 

- first, unlock the database, 
- click the 3 dots by the top right of the app, 
- select the option to change the password,
- input new password, confirm password and click OK.

**Can I delete a database?**

- Yes. Deleting a database removes its file from the app. CryptCage keeps no other copies of it, so the notes in it cannot be recovered afterwards.

**Where are my databases stored?**

- Databases are kept in the app's private storage. Other apps cannot read them, and CryptCage does not ask for any storage permission. To keep a copy somewhere else, use the export option and pick the encrypted copy. It is a CryptCage file, so open it with CryptCage, not a zip tool. To open a database that is stored elsewhere, use the import button on the start screen.

**Can I share my notes to other locations and mediums?**

Yes, notes in a database can be shared to other locations or mediums. To share a note,

- unlock the database
- open note in the database you wish to send or share
- click the 3 dots on the top right of the app
- select share option and choose where you wish to share the note to.

**I have note files in my device storage, can I import them into a database?**

- You can import a whole CryptCage database file with the import button on the start screen.
- Inside an open database, "Import file" adds a file to it. Any supported file type can be added. Text files are kept as files, not turned into notes; copy the text into a new note if you want it there.

**Important note is a feature of CryptCage, how can I mark a note as important?**

To mark a note as important or favorite note,
- unlock the database where the note is contained
- open the note 
- click the star icon on the top of the app and the note is now marked as important/favorite

**I like to format my texts, does CryptCage support markdown text styling?**

- A little. The editor has a preview in its menu. It shows headings, bold, italic, inline code, code blocks, lists, quotes and dividers. Links show only their text. The note itself stays plain text, and the preview is not saved. Tables and images are shown as typed.

**What's the purpose of tags?**

- With tags, you can quickly access notes that carry that tag from the tag filter. For example, you tag a note with software. When you click the tag filter and select software, it brings out all the notes that have the software tag.

**Can I make a manual backup of my database?** 

- Yes. Open the note list and choose "Back up database". It saves a copy of the database file, still encrypted with the same password, and checks the copy before it says the backup is saved. It is safe to keep in cloud storage.
- You can also use "Export" and pick "Encrypted copy (CryptCage file)".

**What are the export options?**

- Plain ZIP and 7-Zip have no password. Anyone who gets the file can read it.
- ZIP (encrypted) uses AES-256 and hides the file names. Open it with 7-Zip or another tool that supports AES ZIP files. Use a long password: this format is much easier to guess than the CryptCage file.
- Encrypted copy (CryptCage file) is the safest choice. It only opens in CryptCage.

**I'm changing my phone, can I transfer my notes?**

- Yes. Export an encrypted copy on the old device, move the file to the new device, and import it on the start screen. Then open it with the same password.

**I forgot my password, can I recover my notes?** 

- No, lost passwords cannot be recovered. Keep the password somewhere safe, for example in a password manager.

**I used an older version of CryptCage. Will my databases still open?**

- Not always. This version cannot open databases from 1.x, or the older single-file format (NCP2). If you have one, keep the app version that can open it and ask through the issue tracker before you update. Databases in the current format open with the same password.

**Can you or someone else read my notes?** 

- No, they are only stored on your device and encrypted with the chosen password, unless that password is compromised or given to someone else.

**Can I read my notes on my PC or on iOS?** 

- No, this is available to only Android devices.

**Are there locked functionalities I need to pay for before use?**

- No, CryptCage is an open source software that is totally free and contains no unnecessary ads and in-app purchases.

**I'm skeptical about my privacy, does the developer have access to and collects any information externally when I utilize CryptCage?**

- No, the developer has no means of collecting your information when the software is utilized. Read the [Privacy policy](Privacy.md)

**I experienced a crash, how can and where do I send a crash report?

If you experienced a crash, you can send a detailed crash report to the developer through the issue tracker of the repository you obtained CryptCage from, preferably with a logcat, to enable the developer to pinpoint the cause of the crash and fix it accordingly.

**I need to make further inquiries, how can I contact the developer?**
For more inquiries, use the issue tracker of the repository you obtained CryptCage from.
