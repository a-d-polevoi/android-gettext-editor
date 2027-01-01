# Contributing to Gettext Editor

Follow the [build instructions](README.md#build), then run `./gradlew test lint`. Debug tests use Robolectric on API 35. Gradle downloads the Android test runtime on the first run.

To run just the editor tests locally, use

```sh
./gradlew testDebugUnitTest --tests "su.some.gettexteditor.EditorTest"
```

- **PO files.** Add round-trip tests in `app/src/test/`. Preserve comments, context, plural forms, flags and obsolete messages. Validate and encode the entire catalog before opening the output stream, which truncates the file.
- **Editor.** Add UI tests in `app/src/testDebug/`. Check that cancelling an edit restores the text and flags, rotating the screen keeps the draft and a failed save leaves changes available for retry.
- **Translations.** Keep `values/strings.xml` and `values-ru/strings.xml` in sync. Preserve placeholders and plural forms. For a new locale, update `res/xml/locales_config.xml` and the [store listing](fastlane/metadata/android/).

See [release verification and F-Droid packaging](docs/fdroid/).
