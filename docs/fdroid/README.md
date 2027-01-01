# F-Droid submission

The candidate is Gettext Editor 0.4.1 (401), package `su.some.gettexteditor`. The app uses the Apache-2.0 license. Store text, release notes and screenshots are in [English](../../fastlane/metadata/android/en-US/) and [Russian](../../fastlane/metadata/android/ru-RU/). Keep both sets in sync. Name each changelog file after the release version code, for example `401.txt`.

## Source build

The proposed recipe uses F-Droid's signing key. An installation signed by the GitHub release key cannot be updated in place with an APK signed by F-Droid. Keep a copy of your documents before switching. For shared signatures, a separate reproducible-build check and signer configuration are needed.

1. Check that the literal version name and code in `app/build.gradle.kts` match the recipe and changelog.
2. Run `./gradlew test lint assembleDebug assembleRelease` without signing credentials. Confirm the application ID, version, minimum SDK and permissions in the release APK.
3. Test opening, editing and saving a copy of a real catalog on Android, including rotation, a read-only provider and plural translations.

## Publication steps

After approval, make the source repository publicly readable and publish the reviewed commit under the matching tag. Pushing a version tag triggers the GitHub release workflow and requires the existing GitHub Actions signing secrets.

Copy [su.some.gettexteditor.yml](su.some.gettexteditor.yml) into a current checkout of [fdroiddata](https://gitlab.com/fdroid/fdroiddata) as `metadata/su.some.gettexteditor.yml`. Pin the initial build's commit to the full public commit ID corresponding to the tag. Run these checks in fdroiddata with the F-Droid toolchain installed.

```sh
fdroid lint -f su.some.gettexteditor
fdroid build --test su.some.gettexteditor:401
fdroid scanner --exit-code su.some.gettexteditor:401
```

Review the [inclusion policy](https://f-droid.org/docs/Inclusion_Policy/) and [submission guide](https://f-droid.org/docs/Submitting_to_F-Droid_Quick_Start_Guide/). Submit the metadata through a merge request to fdroiddata after the checks pass. The F-Droid maintainers review, build and publish accepted submissions.
