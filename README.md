# BLOCKNOTE (Android)

Native **Kotlin + Jetpack Compose** notes app (zero WebView) faithfully implementing the **BLOCKNOTE** neo-brutalist design system — complete with all 4 missing screens built to match the exact visual language.

## Design System
- **Palette:** Warm paper `#FAF7F0`, pure ink `#111111` (2dp borders & hard offset shadows), pastel note cards (`Butter #FFE55C`, `Mint #A8F5D0`, `Coral #FFB4A3`, `Sky #B1ECFF`, `Paper #FFFFFF`), vermilion primary `#FF5C35`, and full dark-mode tokens (`#121212` surface, `#CFC8BA` outline, `#635E57` shadow).
- **Typography (bundled offline TTFs):** `Red Hat Display` (700/800), `Commissioner` (400/700), `Source Code Pro` (600/700).
- **Interaction:** Tactile zero-blur hard shadows with 90ms press displacement matching the original spec.

## Screens
1. **Home** — Sticky header with brand/menu button, layout toggle (mixed grid ↔ list), settings button, live search (`#tags` supported), category chips (`ALL`, `PINNED`, `WORK`, `LISTS`, `IDEAS` + custom tags), Pinned & Recent sections, non-overlapping `+ New Note` button, and slide-out Sidebar Drawer.
2. **Note Editor** *(filled missing screen)* — Full-screen editor with seamless Text ↔ Checklist toggle, color swatches, tag picker + inline custom tag creation, full-width card toggle, pin/archive/trash actions, word count, timestamp, and autosave.
3. **Archive** *(filled missing screen)* — Searchable archived notes with grid/list toggle, quick Restore (with Undo snackbar), and Move to Trash.
4. **Trash** *(filled missing screen)* — Warning banner, per-note Restore & Delete Forever, Empty Trash button, and optional confirmation dialogs.
5. **Settings** *(filled missing screen)* — Theme mode (Light / Dark / System), default Home layout, default note color, confirm-before-delete toggle, custom tag manager, offline JSON Export/Import backup (SAF), demo reset, and app version info.

## Bugs Fixed from the HTML Prototype
- Fixed overlapping `+ New Note` FAB obscuring bottom card text/date via proper scroll content padding and edge-to-edge insets.
- Fixed List → Grid toggle losing full-width (`col-span-2`) card spans permanently.
- Replaced text-matching `localStorage` arrays with Room SQLite using stable UUIDs, indexed queries, and reactive `Flow` state.
- Bundled static Google Fonts locally for offline reliability and crisp rendering.
- Fixed drawer tap-through on empty sidebar areas.

## Build & Tests
```bash
./gradlew testDebugUnitTest lintDebug assembleRelease
```

## Permanent Release Signing
Release APKs are signed (v1/v2/v3) with a permanent **4096-bit RSA PKCS12** keystore (valid until May 15, 2054).
- Local builds read from gitignored `keystore.properties` (never commit `*.jks`, `*.keystore`, or `keystore.properties`).
- GitHub Actions reads from repository secrets: `BLOCKNOTE_KEYSTORE_BASE64`, `BLOCKNOTE_STORE_PASSWORD`, `BLOCKNOTE_KEY_ALIAS`, `BLOCKNOTE_KEY_PASSWORD`.
- Public certificate SHA-256 fingerprint: `5F:AA:8B:BA:FA:54:B6:36:84:C5:6E:9B:66:0F:B1:36:86:A3:DF:1F:1A:46:9A:32:7C:56:22:AC:F0:53:91:72`
