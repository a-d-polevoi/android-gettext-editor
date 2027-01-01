# Contributing to Gettext Editor

Follow the [build instructions](README.md#build-and-test) and run `./gradlew test lint` before submitting a change.

## Editor architecture

- `MainActivity` opens content URIs from the system document picker or an external `ACTION_VIEW` intent.
- `FileViewModel` owns the current document, entries, search query, status filter and edit draft. Applying a draft commits the translation and any change to the fuzzy flag together. Cancel discards both. Only the toolbar Save action writes to the document.
- `EntryListScreen` applies the filters and owns the scroll position and discard dialog. Navigation includes incomplete plural translations and fuzzy entries. If the next item is hidden, the screen resets the filters and scrolls after recomposition.
- `CatalogIO` checks size, encoding and header constraints. It encodes the entire catalog before opening the output stream in `wt` mode to truncate any remaining bytes.
- `PoParser` and `PoWriter` handle PO fields and escapes. Preserve context, comments, indexed plural forms, obsolete messages and unrelated flags. Keep the data layer independent of Android resources.

## Localization

Keep the default English strings in `app/src/main/res/values/` and Russian strings in `values-ru/` in sync. Preserve positional arguments and supply all plural categories for the locale. The catalog header determines how many translation fields to show, independently of the interface language.

Map catalog failures to resources in `EditorError.kt`. Avoid displaying exception messages from document providers. When adding a language, update `res/xml/locales_config.xml` and [the store listing](fastlane/metadata/android/).

## Tests

JVM tests run in debug and release. Debug adds Compose UI tests with Robolectric on API 35. To run just the editor scenarios, use

```sh
./gradlew testDebugUnitTest --tests "su.some.gettexteditor.EditorTest"
```

Add regression cases for parser and writer changes in `app/src/test/`. Cover user interactions in `app/src/testDebug/`. Test both languages on narrow screens and check that cancelling an edit, rotating the device and retrying a failed write preserve the expected state.

See the [F-Droid guide](docs/fdroid/) for release preparation.
