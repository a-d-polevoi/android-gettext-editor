# Gettext Editor

An Android app for editing `.po` and `.pot` gettext translation files on-device.

[<img src="https://f-droid.org/badge/get-it-on.png" alt="Get it on F-Droid" height="80">](https://f-droid.org/packages/su.some.gettexteditor)
&nbsp;
[<img src="https://img.shields.io/github/v/release/a-d-polevoi/android-gettext-editor" alt="GitHub release">](https://github.com/a-d-polevoi/android-gettext-editor/releases/latest)

## Features

- Open `.po` / `.pot` files from any file manager or app that can share files
- Browse all translation entries in a scrollable list
- Untranslated entries (empty `msgstr`) are highlighted so you can find gaps quickly
- Edit translations with a full-screen text field; source string is always visible for reference
- Save changes back to the original file
- Preserves all comments, metadata, and formatting — round-trip safe
- No internet access required; no tracking or analytics

## Supported format

- Standard gettext `.po` and `.pot` files
- Multiline strings and escape sequences
- Header entries
- Obsolete entries (`#~` prefix) are preserved as-is
- Not supported: plural forms (`msgid_plural`), message context (`msgctxt`)

## Requirements

- Android 8.0 (API 26) or later

## Build from source

```bash
git clone https://github.com/a-d-polevoi/android-gettext-editor.git
cd android-gettext-editor
./gradlew assembleDebug
# APK output: app/build/outputs/apk/debug/app-debug.apk
```

Run tests:
```bash
./gradlew test
```

## License

Apache License 2.0 — see [LICENSE](LICENSE).
