# Gettext Editor

English · [Русский](README.ru.md)

Edit gettext translations (`.po`) and templates (`.pot`) on Android 8.0 or later. The editor supports English and Russian. It has no Internet permission, ads or analytics.

[Download APK](https://github.com/a-d-polevoi/android-gettext-editor/releases/latest) · [Report a bug](https://github.com/a-d-polevoi/android-gettext-editor/issues)

## Editing a translation

1. Tap **Open File** or choose the editor from your file manager’s **Open with** menu.
2. Search by source, translation or context. **Next unfinished** finds missing translations, incomplete plural forms and messages marked `fuzzy`.
3. Edit the translation. **Mark reviewed** clears the `fuzzy` flag. **Cancel** restores the original text and flag.
4. Tap **Apply** to keep the edit in memory. Tap **Save** on the toolbar to write changes to the original file.

Saving requires write access. Back up important files because an interrupted write can leave a partial file. Drafts survive screen rotation but are lost if Android stops the app process.

The app only opens files you select. If you choose a cloud provider, it may sync the file.

## File format

Open UTF-8 files up to 8 MiB and 50,000 entries. Each entry can have up to 32 plural forms and 10,000 comment lines. If you convert a file to UTF-8, update the header’s `charset` too.

The editor preserves comments and obsolete messages. Obsolete messages are read-only. Saving normalizes line wrapping, line endings and spacing between entries, and removes the UTF-8 BOM.

## Build

Install JDK 21, Android SDK Platform 35 and Build Tools 34.0.0. Set `ANDROID_HOME` to the SDK path and run `./gradlew assembleDebug`.

[Tests and development](CONTRIBUTING.md) · [F-Droid](docs/fdroid/) · [Apache License 2.0](LICENSE)

Copyright 2026 a-d-polevoi
