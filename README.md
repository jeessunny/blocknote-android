# BLOCKNOTE (Android) — Alpha v0.1.1

Native **Kotlin + Jetpack Compose** notes app (zero WebView) implementing the **BLOCKNOTE** neo-brutalist design system.

## Screens & Features
1. **Home** — Brand/menu button (opens sidebar for Archive, Trash, and Settings), layout toggle (mixed auto-width grid ↔ list), top-right **Sort** button (*Recently Updated*, *Newest Created*, *Title A–Z*), live search (`#tags` supported), dynamic tag filter chips, Pinned & Recent sections, **long-press Quick Actions** on cards (Pin/Unpin, Color, Archive, Trash with Undo), and non-overlapping `+ New Note` button.
2. **Note Editor** — Random pastel background color on every new note, inline **Bold** (`**`), *Italic* (`*`), and <u>Underline</u> (`__`) formatting with zero-gap rendering, selection-based inline to-do checkboxes mixed with normal text, optional tags (no auto-tag on new notes), inline `#tag` creation, pin/archive/trash actions, word/task counter, and debounced autosave. Card width on Home adjusts automatically based on note length.
3. **Archive** — Searchable archived notes with grid/list toggle, Restore (with Undo snackbar), and Move to Trash.
4. **Trash** — Read-only protection on trashed notes, Restore, Delete Forever, Empty Trash, confirmation dialogs, and optional **30-day auto-purge**.
5. **Settings** — Theme mode (Light / Dark / System), default Home layout, confirm-before-delete switch, **Auto-purge Trash (30 days)** switch, full tag management (including deleting starter `WORK`, `LIST`, `IDEAS` tags), offline JSON Export/Import backup (SAF), Restore Welcome Note, and dynamic alpha version badge.

## Build & Tests
```bash
./gradlew testDebugUnitTest lintDebug assembleRelease
```

## Permanent Release Signing
Release APKs are signed (v2/v3) with a permanent **4096-bit RSA PKCS12** keystore (valid until May 15, 2054).
- Public certificate SHA-256 fingerprint: `5F:AA:8B:BA:FA:54:B6:36:84:C5:6E:9B:66:0F:B1:36:86:A3:DF:1F:1A:46:9A:32:7C:56:22:AC:F0:53:91:72`
