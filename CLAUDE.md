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
| `PoParser` (singleton object) | Parses `.po` text into `List<PoEntry>`. Handles multiline values, escape sequences, comments, obsolete entries (`#~`), `msgctxt`, and plural forms (`msgid_plural` / `msgstr[N]`). |
| `PoWriter` (singleton object) | Serializes `List<PoEntry>` back to `.po` text. Splits long strings across multiple quoted lines. |
| `PoEntry` | Data class with all gettext fields. Computed properties: `isHeader` (msgid empty and not obsolete), `isPlural` (msgidPlural != null), `isFuzzy` (has `#, fuzzy` comment flag). |
| `MainActivity` | Handles `ACTION_VIEW` intent for external `.po` file opens, and document picker result via `ActivityResultContracts.OpenDocument`. |

### UI Screens

- **`FilePickerScreen`** — entry point, single "Open File" button
- **`EntryListScreen`** — `LazyColumn` of entries with a progress header (translated/total + fuzzy count + linear progress bar); each entry shows a status icon (check/warning/empty circle), badges for fuzzy/plural/obsolete/context, and highlights untranslated rows with error container color; TopAppBar with Save/Open icons; SnackbarHost for errors and save success
- **`EntryEditDialog`** — `AlertDialog` showing selectable source text (`msgid` and optional `msgidPlural`), optional `msgctxt`, fuzzy warning with a "Clear fuzzy" button, and one or more `OutlinedTextField`s for translation (one per plural form when `isPlural`, otherwise a single field)

### State

`EditorUiState` in `FileViewModel`:
```kotlin
data class EditorUiState(
    val fileUri: Uri? = null,
    val fileName: String = "",
    val entries: List<PoEntry> = emptyList(),
    val isDirty: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val saveSuccess: Boolean = false,
    val pluralCount: Int = 2   // extracted from Plural-Forms header
)
```

`PoEntry` data class:
```kotlin
data class PoEntry(
    val comments: List<String> = emptyList(),
    val msgctxt: String? = null,
    val msgid: String = "",
    val msgidPlural: String? = null,
    val msgstr: String = "",
    val msgstrPlurals: List<String> = emptyList(),
    val isObsolete: Boolean = false
)
// computed: isHeader, isPlural, isFuzzy
```

## PO Format Notes

- `PoParser` and `PoWriter` support the full gettext standard: `msgctxt`, `msgid_plural`, `msgstr[N]` plural forms, obsolete entries (`#~`), and fuzzy flags (`#, fuzzy`).
- `pluralCount` is read from `nplurals=N` in the `Plural-Forms:` header entry; defaults to 2 if absent.
- Obsolete entries are parsed into real `PoEntry` fields (with `isObsolete = true`), not treated as opaque comment lines. They are read-only in the UI.
- File is saved with `"wt"` mode (truncate), requiring a persistent URI permission taken in `loadFile()`.
- `PoParser` and `PoWriter` are designed for round-trip fidelity; `PoWriterTest` has a full round-trip test.
