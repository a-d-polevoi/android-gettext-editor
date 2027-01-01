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
./gradlew testDebugUnitTest --tests "su.some.gettexteditor.PoParserTest"
```

## Architecture

**Data flow:** File URI → `PoParser.parse()` → `List<PoEntry>` stored in `FileViewModel` → Compose UI → user edits `PoEntry.msgstr` / `msgstrPlurals` → `PoWriter.write()` → saved back to URI.

### Key Classes

| Class | Role |
|---|---|
| `FileViewModel` | Single AndroidViewModel holding `EditorUiState` (StateFlow). Owns file operations and an in-memory draft with begin, change, confirm and cancel actions. |
| `PoParser` (singleton object) | Parses `.po` text into `List<PoEntry>`. Also owns `extractPluralCount(entries)` — placed here because it is a pure function over `List<PoEntry>` and needs to be testable without Android infrastructure. |
| `PoWriter` (singleton object) | Serializes `List<PoEntry>` back to `.po` text. Splits multiline strings across multiple quoted lines. |
| `PoEntry` | Data class with all gettext fields. Computed properties: `isHeader` (msgid empty and not obsolete), `isPlural` (msgidPlural != null), `isFuzzy` (has `#, fuzzy` flag — uses exact token split, not substring match). |
| `MainActivity` | Handles `ACTION_VIEW` intent for external `.po` file opens, and document picker result via `ActivityResultContracts.OpenDocument`. |

### UI Screens

- **`FilePickerScreen`** — entry point, single "Open File" button
- **`EntryListScreen`** — `LazyColumn` of entries with search, status filter chips (All / Untranslated / Fuzzy), a progress header, and an Extended FAB for "Next Untranslated". Most local UI state lives here: `searchQuery`, `statusFilter`, `discardTarget`, `pendingScrollToIndex`.
- **`EntryEditDialog`** — `AlertDialog` showing selectable source text, optional `msgctxt`, fuzzy warning with "Mark reviewed" button, and one or more `OutlinedTextField`s for translation (one per plural form). Confirming auto-advances to the next untranslated entry.

### State split

`FileViewModel` owns all persistent/file state (`EditorUiState`). `EntryListScreen` owns all transient UI state. The two communicate only through the `uiState: EditorUiState` parameter and callback lambdas — there is no shared mutable state between them.

`EditorUiState`:
```kotlin
data class EditorUiState(
    val draft: EditDraft? = null,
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

- `CatalogIO` checks the input size and UTF-8 encoding, then `PoParser` strips an initial BOM. The writer encodes the whole document before opening the output stream with `"wt"` to truncate stale bytes.
- The active draft survives activity recreation in the ViewModel. Confirm applies the text and any fuzzy flag change together. Cancel discards both.
- **Pending scroll:** When "Next Untranslated" lands on an entry that is filtered out, `EntryListScreen` clears the search/filter and stores the target index in `pendingScrollToIndex`. A `LaunchedEffect` on `(pendingScrollToIndex, filteredIndices)` fires once the filter resets and the item becomes visible, then scrolls and opens the dialog.
- **`filteredIndices`** is a `remember`-computed `List<Int>` mapping visible list positions to `uiState.entries` indices. All scrolling uses these positions directly (0-based, no header item offset).

## PO Format Notes

- `PoParser` and `PoWriter` support these gettext features: `msgctxt`, `msgid_plural`, `msgstr[N]` plural forms, obsolete entries (`#~`), and fuzzy flags (`#, fuzzy`).
- Obsolete entries are parsed into real `PoEntry` fields (`isObsolete = true`), not treated as opaque comment lines. They are read-only in the UI.
- `PoParser` and `PoWriter` are designed for round-trip fidelity; `PoWriterTest` has a full round-trip test.

## Tests

JVM tests run in debug and release. Debug adds Compose UI regression tests with Robolectric on API 35.

| Class | Coverage |
|---|---|
| `PoParserTest` | All parse paths: multiline, escape sequences, plurals, obsolete, msgctxt, fuzzy, CRLF, `extractPluralCount` |
| `PoWriterTest` | Encoding, field ordering, round-trips for all entry types |
| `PoEntryTest` | Flags, plurals, completion status and navigation |
| `CatalogRegressionTest`, `CatalogIOTest` | Input validation, limits, encoding and preservation of records |
| `EditorTest` | Drafts, recreation, navigation, file errors and writes |
