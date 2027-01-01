# Gettext Editor

English · [Русский](README.ru.md)

Edit UTF-8 gettext catalogs (`.po`) and templates (`.pot`) on Android 8.0 or later.
The editor runs offline and requests no Internet permission. The interface follows the system language and supports English and Russian. On Android 13 and later, you can also choose the app language in Android settings.

## Editing a catalog

1. Tap **Open File** and select a document. You can also use **Open with** in a file manager that provides a compatible content URI.
2. Search by source, plural source, context or translation. **Next unfinished** includes incomplete plural forms and messages marked for review.
3. Edit a message. **Mark reviewed** removes the fuzzy flag when you confirm. **Cancel** discards the draft, including the flag change.
4. Tap **Apply** in the dialog to keep the edit in memory. Use the **Save** icon in the toolbar to write changes to the original document.

The file provider must allow writing. Keep a backup of important files. A write interrupted by the provider may leave a partial file. Drafts survive screen rotation but can be lost when Android terminates the process.

## Supported files

The editor supports multiline strings, common escaped characters, message context, indexed plural translations, headers, comments and obsolete messages. Obsolete messages are read-only. Saving normalizes line wrapping, spacing and line endings, and removes the UTF-8 BOM.

Convert legacy encodings to UTF-8 and update the charset in the header before opening. The editor rejects unsupported syntax and limits catalogs to 8 MiB, 50,000 entries, 32 plural forms per message and 10,000 comment lines per entry.

## Privacy

The app processes documents on the device. It uses Android's document picker and accesses the document you select. It has no ads, analytics or tracking. A cloud storage provider you choose may sync the file under its own policy.

## Build and test

Use JDK 21, Android SDK Platform 35 and Build Tools 34.0.0. Set `ANDROID_HOME` to the SDK path.

```sh
./gradlew test lint assembleDebug
./gradlew assembleRelease
```

Debug tests include Robolectric UI checks on API 35. Gradle downloads the test runtime on the first run. The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`. Gradle writes `app/build/outputs/apk/release/app-release-unsigned.apk`. GitHub Actions signs the APK separately after comparing two independent builds.

See [Contributing](CONTRIBUTING.md) for developer notes and [F-Droid submission notes](docs/fdroid/) for the source build and release checks.

## License

Copyright 2026 a-d-polevoi

[Apache License 2.0](LICENSE)
