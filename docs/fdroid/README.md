# F-Droid submission

The candidate is Gettext Editor 0.4.1 (401), package `su.some.gettexteditor`. The app uses the Apache-2.0 license. Store text, release notes and screenshots are in [English](../../fastlane/metadata/android/en-US/) and [Russian](../../fastlane/metadata/android/ru-RU/). Keep both sets in sync. Name each changelog file after the release version code, for example `401.txt`.

## Source revision and eligibility

The v0.4.1 tag contains a nonstandard license file. The draft recipe pins [ddf157b](https://github.com/a-d-polevoi/android-gettext-editor/commit/ddf157bcde099ec04e4cb7ed961341dd091b1daf), which restores the [standard Apache 2.0 text](../../LICENSE). Only the license, documentation and proposed F-Droid metadata changed between the tag and that revision. Verify its build against the signed v0.4.1 APK. For a newer release, update the version, code, changelogs and full source commit together.

Before requesting inclusion in the main F-Droid repository, check the [current quality criteria](https://f-droid.org/docs/Inclusion_Policy/#quality-control). They normally call for at least six months of active public development. If an exception applies, include supporting evidence in the merge request. The policy lists demonstrated users, an author who maintains other apps on F-Droid, and apps developed solely for an event.

## Reproducible builds

The recipe uses `Binaries` to fetch the signed GitHub release. `AllowedAPKSigningKeys` pins the SHA-256 certificate fingerprint from v0.4.0. F-Droid must be able to reproduce the APK from source and verify the upstream signature. Never send the keystore to F-Droid. A change of signer would prevent an in-place update.

The [Release workflow](../../.github/workflows/release.yml) builds from a checkout and a source archive on separate runners. Both use Gradle 8.7, JDK 21, Android SDK 35 and Build Tools 34.0.0. Gradle produces unsigned files. A separate job compares them, signs one with the existing GitHub Actions secrets and checks the certificate. It then copies only the signature material to the independent build and requires a byte-for-byte match.

Run **Actions → Release → Run workflow** on `main` to check a candidate without publishing. Updates to the workflow and verifier on `main` also run this check. Only version tag pushes can publish. The verified APK stays in Actions artifacts for seven days.

### Verify locally

Use a clean checkout of the exact source revision and the matching signed GitHub APK. Put the Android Build Tools on `PATH` and install the verifier in a Python 3.11+ virtual environment. From the repository root, run

```sh
export PATH="$ANDROID_HOME/build-tools/34.0.0:$PATH"
python3 -m pip install --only-binary=:all: --require-hashes -r scripts/verification-requirements.txt
./gradlew --no-build-cache clean :app:assembleRelease
scripts/verify-apk.sh /path/to/gettexteditor-0.4.1.apk app/build/outputs/apk/release/app-release-unsigned.apk
```

The check requires a single signer matching v0.4.0. It rejects debug and Preview builds. No private key is needed for verification.

## Publication steps

Before submission, check the candidate on Android and confirm that the pinned source and signed release APK are publicly accessible without credentials. Verify the signed APK against the pinned source. Pushing a new version tag triggers the GitHub release workflow and requires the existing GitHub Actions signing secrets.

Copy [su.some.gettexteditor.yml](su.some.gettexteditor.yml) into a current checkout of [fdroiddata](https://gitlab.com/fdroid/fdroiddata) as `metadata/su.some.gettexteditor.yml`. Use the full commit hash verified above. Explain any difference from the release tag in the merge request. Run these checks in fdroiddata with the F-Droid toolchain installed.

```sh
fdroid lint -f su.some.gettexteditor
fdroid build --test su.some.gettexteditor:401
fdroid scanner --exit-code su.some.gettexteditor:401
```

Review the [inclusion policy](https://f-droid.org/docs/Inclusion_Policy/) and [submission guide](https://f-droid.org/docs/Submitting_to_F-Droid_Quick_Start_Guide/). Submit the metadata through a merge request to fdroiddata after the checks pass. The F-Droid maintainers review, build and publish accepted submissions.
