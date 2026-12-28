# BLOCKNOTE (Android) — Alpha v0.1.0

Native **Kotlin + Jetpack Compose** notes app (zero WebView) implementing the **BLOCKNOTE** neo-brutalist design system.

## Design System
- **Palette:** Warm paper `#FAF7F0`, pure ink `#111111` (2dp borders & hard offset shadows), pastel note cards (`Butter #FFE55C`, `Mint #A8F5D0`, `Coral #FFB4A3`, `Sky #B1ECFF`, `Paper #FFFFFF`), vermilion primary `#FF5C35`, and full dark-mode tokens (`#121212` surface, `#CFC8BA` outline, `#635E57` shadow).
- **Typography (bundled offline TTFs):** `Red Hat Display` (700/800), `Commissioner` (400/700), `Source Code Pro` (600/700).
- **Interaction:** Tactile zero-blur hard shadows with 90ms press displacement across all interactive buttons (including the search bar `GO` button).

## Screens
1. **Home** — Brand/menu button (opens sidebar for Archive & Trash), layout toggle (mixed grid ↔ list), Settings gear icon, live search (`#tags` supported), dynamic tag filter chips, Pinned & Recent sections, and non-overlapping `+ New Note` button.
2. **Note Editor** — Mixed normal text + inline selection-based to-do checkboxes in the same note, interactive checkbox tapping, color swatches, optional tag selection (no auto-tag on new notes), inline `#tag` creation, full-width vs half-width Home card toggle, pin/archive/trash actions, word/task counter, and debounced autosave.
3. **Archive** — Searchable archived notes with grid/list toggle, Restore (with Undo snackbar), and Move to Trash.
4. **Trash** — Read-only protection on trashed notes, Restore, Delete Forever, Empty Trash, and confirmation dialogs.
5. **Settings** — Theme mode (Light / Dark / System), default Home layout, default note color, confirm-before-delete switch, full tag management (including deleting starter `WORK`, `LIST`, `IDEAS` tags), offline JSON Export/Import backup (SAF), Restore Welcome Note, and dynamic alpha version badge.

## Build & Tests
```bash
./gradlew testDebugUnitTest lintDebug assembleRelease
```

## Permanent Release Signing
Release APKs are signed (v2/v3) with a permanent **4096-bit RSA PKCS12** keystore (valid until May 15, 2054).
- Local builds read from gitignored `keystore.properties` (never commit `*.jks`, `*.keystore`, or `keystore.properties`).
- GitHub Actions reads from repository secrets: `BLOCKNOTE_KEYSTORE_BASE64`, `BLOCKNOTE_STORE_PASSWORD`, `BLOCKNOTE_KEY_ALIAS`, `BLOCKNOTE_KEY_PASSWORD`.
- Public certificate SHA-256 fingerprint: `5F:AA:8B:BA:FA:54:B6:36:84:C5:6E:9B:66:0F:B1:36:86:A3:DF:1F:1A:46:9A:32:7C:56:22:AC:F0:53:91:72`
