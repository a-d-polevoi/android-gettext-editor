# F-Droid submission

The candidate is Gettext Editor 0.4.1 (401), package `su.some.gettexteditor`. The app uses the Apache-2.0 license. Store text, release notes and screenshots are in [English](../../fastlane/metadata/android/en-US/) and [Russian](../../fastlane/metadata/android/ru-RU/). Keep both sets in sync. Name each changelog file after the release version code, for example `401.txt`.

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

Before submission, check the candidate on Android, make the approved source public and ensure the version tag points to the exact verified commit. Confirm that the release APK is publicly downloadable and passes the local check. Pushing a version tag triggers the GitHub release workflow and requires the existing GitHub Actions signing secrets.

Copy [su.some.gettexteditor.yml](su.some.gettexteditor.yml) into a current checkout of [fdroiddata](https://gitlab.com/fdroid/fdroiddata) as `metadata/su.some.gettexteditor.yml`. Pin the initial build's commit to the full public commit ID corresponding to the tag. Run these checks in fdroiddata with the F-Droid toolchain installed.

```sh
fdroid lint -f su.some.gettexteditor
fdroid build --test su.some.gettexteditor:401
fdroid scanner --exit-code su.some.gettexteditor:401
```

Review the [inclusion policy](https://f-droid.org/docs/Inclusion_Policy/) and [submission guide](https://f-droid.org/docs/Submitting_to_F-Droid_Quick_Start_Guide/). Submit the metadata through a merge request to fdroiddata after the checks pass. The F-Droid maintainers review, build and publish accepted submissions.
