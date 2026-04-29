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

**Data flow:** File URI → `PoParser.parse()` → `List<PoEntry>` stored in `FileViewModel` → Compose UI → user edits `PoEntry.msgstr` → `PoWriter.write()` → saved back to URI.

### Key Classes

| Class | Role |
|---|---|
| `FileViewModel` | Single AndroidViewModel holding `EditorUiState` (StateFlow). Owns `loadFile()`, `updateEntry()`, `saveFile()`. |
| `PoParser` (singleton object) | Parses `.po` text into `List<PoEntry>`. Handles multiline values, escape sequences, comments, and obsolete entries (`#~`). |
| `PoWriter` (singleton object) | Serializes `List<PoEntry>` back to `.po` text. Splits long strings across multiple quoted lines. |
| `PoEntry` | Data class: `comments`, `msgid`, `msgstr`, `isHeader`. `isHeader` is true when `msgid` is empty. |
| `MainActivity` | Handles `ACTION_VIEW` intent for external `.po` file opens, and document picker result via `ActivityResultContracts.OpenDocument`. |

### UI Screens

- **`FilePickerScreen`** — entry point, single "Open File" button
- **`EntryListScreen`** — `LazyColumn` of entries; highlights untranslated (empty `msgstr`) with error container color; TopAppBar with Save/Open icons; SnackbarHost for errors and save success
- **`EntryEditDialog`** — `AlertDialog` with selectable source text and multiline `OutlinedTextField` for translation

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
    val saveSuccess: Boolean = false
)
```

## PO Format Notes

- Unsupported gettext features are silently ignored: `msgid_plural`, `msgctxt`, plural forms
- Obsolete entries (`#~` prefix) are preserved as opaque comment lines
- `PoParser` and `PoWriter` are designed for round-trip fidelity; `PoWriterTest` has a full round-trip test
- File is saved with `"wt"` mode (truncate), requiring a persistent URI permission taken in `loadFile()`
