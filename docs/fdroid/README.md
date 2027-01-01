# Release verification and F-Droid

The [recipe](su.some.gettexteditor.yml) pins [838cd44](https://github.com/a-d-polevoi/android-gettext-editor/commit/838cd4497f65a9da36ac9aba73649a6d47e007fa). It differs from [v0.4.2](https://github.com/a-d-polevoi/android-gettext-editor/compare/v0.4.2...838cd4497f65a9da36ac9aba73649a6d47e007fa) only by two PNG store icons.

## Verify an APK

Use a clean checkout of the pinned revision and its signed GitHub APK. Follow the [build instructions](../../README.md#build) and activate a Python 3.11+ virtual environment. From the project root, run

```sh
export PATH="$ANDROID_HOME/build-tools/34.0.0:$PATH"
python3 -m pip install --only-binary=:all: --require-hashes -r scripts/verification-requirements.txt
./gradlew --no-build-cache clean :app:assembleRelease
scripts/verify-apk.sh /path/to/gettexteditor-0.4.2.apk app/build/outputs/apk/release/app-release-unsigned.apk
```

The script checks the v0.4.0 signing certificate, copies the signature to the rebuilt APK and compares both files byte for byte. Verification needs no private key.

## Release and submit

1. Update the version in `app/build.gradle.kts` and add a changelog named after the version code in [both locales](../../fastlane/metadata/android/).
2. Run the [Release workflow](../../.github/workflows/release.yml) on `main` to compare builds from a checkout and a source archive. Only pushing a version tag publishes the APK.
3. Update the versions and full commit hash in the recipe. Check public access to the source and APK, verify the build and test it on Android.
4. Copy the recipe to `metadata/su.some.gettexteditor.yml` in [fdroiddata](https://gitlab.com/fdroid/fdroiddata). Run these checks there for the selected version.

```sh
fdroid lint -f su.some.gettexteditor
fdroid build --test su.some.gettexteditor:402
fdroid scanner --exit-code su.some.gettexteditor:402
```

Follow the [submission guide](https://f-droid.org/docs/Submitting_to_F-Droid_Quick_Start_Guide/). In the merge request, explain any difference from the tag and document any [exception to the public development requirement](https://f-droid.org/docs/Inclusion_Policy/#quality-control).
