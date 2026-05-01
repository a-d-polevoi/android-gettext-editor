# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Android app for editing `.po` / `.pot` gettext translation files on-device. Built with Jetpack Compose and MVVM architecture.

- **Package:** `su.some.gettexteditor`
- **Min SDK:** 26 (Android 8.0), **Target SDK:** 35
- **Build tools:** AGP 8.5.0, Kotlin 2.0.0, Compose BOM 2024.09.00

## Build & Run

```bash
./gradlew assembleDebug        # build debug APK
./gradlew installDebug         # build and install on connected device/emulator
./gradlew test                 # run unit tests
./gradlew connectedAndroidTest # run instrumented tests on device
./gradlew lint                 # run lint checks

# Run a single test class
./gradlew test --tests "su.some.gettexteditor.PoParserTest"
```

## Architecture

**Data flow:** File URI → `PoParser.parse()` → `List<PoEntry>` stored in `FileViewModel` → Compose UI → user edits `PoEntry.msgstr` / `msgstrPlurals` → `PoWriter.write()` → saved back to URI.

### Key Classes

| Class | Role |
|---|---|
| `FileViewModel` | Single AndroidViewModel holding `EditorUiState` (StateFlow). Owns `loadFile()`, `updateEntry()`, `updateEntryPlurals()`, `clearFuzzy()`, `saveFile()`. |
| `PoParser` (singleton object) | Parses `.po` text into `List<PoEntry>`. Also owns `extractPluralCount(entries)` — placed here because it is a pure function over `List<PoEntry>` and needs to be testable without Android infrastructure. |
| `PoWriter` (singleton object) | Serializes `List<PoEntry>` back to `.po` text. Splits long strings across multiple quoted lines. |
| `PoEntry` | Data class with all gettext fields. Computed properties: `isHeader` (msgid empty and not obsolete), `isPlural` (msgidPlural != null), `isFuzzy` (has `#, fuzzy` flag — uses exact token split, not substring match). |
| `MainActivity` | Handles `ACTION_VIEW` intent for external `.po` file opens, and document picker result via `ActivityResultContracts.OpenDocument`. |

### UI Screens

- **`FilePickerScreen`** — entry point, single "Open File" button
- **`EntryListScreen`** — `LazyColumn` of entries with search, status filter chips (All / Untranslated / Fuzzy), a progress header, and an Extended FAB for "Next Untranslated". Most local UI state lives here: `editingIndex`, `searchQuery`, `statusFilter`, `discardTarget`, `pendingScrollToIndex`.
- **`EntryEditDialog`** — `AlertDialog` showing selectable source text, optional `msgctxt`, fuzzy warning with "Mark reviewed" button, and one or more `OutlinedTextField`s for translation (one per plural form). Confirming auto-advances to the next untranslated entry.

### State split

`FileViewModel` owns all persistent/file state (`EditorUiState`). `EntryListScreen` owns all transient UI state. The two communicate only through the `uiState: EditorUiState` parameter and callback lambdas — there is no shared mutable state between them.

`EditorUiState`:
```kotlin
data class EditorUiState(
    val fileUri: Uri? = null,
    val fileName: String = "",
    val entries: List<PoEntry> = emptyList(),
    val isDirty: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val saveSuccess: Boolean = false,
    val pluralCount: Int = 2   // extracted from Plural-Forms header by PoParser.extractPluralCount
)
```

### Non-obvious behaviors

- **File save uses `"wt"` mode** (write + truncate) on the `ContentResolver` `OutputStream`. This is critical to avoid stale bytes when the new content is shorter than the old. The matching persistent URI permission is taken during `loadFile()`.
- **BOM stripping:** `loadFile()` calls `removePrefix("﻿")` on the raw UTF-8 string before parsing.
- **Pending scroll:** When "Next Untranslated" lands on an entry that is filtered out, `EntryListScreen` clears the search/filter and stores the target index in `pendingScrollToIndex`. A `LaunchedEffect` on `(pendingScrollToIndex, filteredIndices)` fires once the filter resets and the item becomes visible, then scrolls and opens the dialog.
- **`filteredIndices`** is a `remember`-computed `List<Int>` mapping visible list positions to `uiState.entries` indices. All scrolling uses these positions directly (0-based, no header item offset).

## PO Format Notes

- `PoParser` and `PoWriter` support the full gettext standard: `msgctxt`, `msgid_plural`, `msgstr[N]` plural forms, obsolete entries (`#~`), and fuzzy flags (`#, fuzzy`).
- Obsolete entries are parsed into real `PoEntry` fields (`isObsolete = true`), not treated as opaque comment lines. They are read-only in the UI.
- `PoParser` and `PoWriter` are designed for round-trip fidelity; `PoWriterTest` has a full round-trip test.

## Tests

Unit tests only (no instrumented tests yet). All tests are pure JVM — no Robolectric or Android dependencies.

| Class | Coverage |
|---|---|
| `PoParserTest` | All parse paths: multiline, escape sequences, plurals, obsolete, msgctxt, fuzzy, CRLF, `extractPluralCount` |
| `PoWriterTest` | Encoding, field ordering, round-trips for all entry types |
| `PoEntryTest` | All three computed properties (`isHeader`, `isPlural`, `isFuzzy`) including edge cases |
