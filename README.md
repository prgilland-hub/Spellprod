# Spelling Practice

An Android app that helps children practice their school spelling words. A grown-up photographs the word list, checks the words, and the child practices them in steps:

1. One letter missing
2. Several letters missing
3. Only the first letter shown
4. Only the spoken word

Two correct answers in a row move a word up a step, and a miss moves it back one. A word is mastered after two correct answers in a row at step 4. These numbers are at the top of `core/src/main/kotlin/com/spellingpractice/core/Practice.kt`.

Finishing a round each day builds a streak. Every seven days in a row earn a streak saver, which covers one missed day. An optional daily reminder is skipped once everyone has practiced.

Photos, words and progress stay on the device. The app goes online only to look for a new version of itself.

## Layout

- `core`: practice rules, photo text cleanup and saved data. Plain Kotlin with no Android code.
- `app`: screens, speech, recording and photo reading (ML Kit, on the device).

## Build

You need JDK 17 or later and the Android SDK.

    ./gradlew :core:test :app:testDirectDebugUnitTest
    ./gradlew :app:connectedDirectDebugAndroidTest   # photo reading, needs a device or emulator
    ./gradlew :app:assembleDirectRelease

A release build is signed only if `keystore.properties` exists in the top folder, with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`. Android only installs an update over the existing app if both are signed with the same key, so keep that key safe and out of this repository.

## Updates

There are two versions of the app, with the same application id:

- `direct` updates itself. It reads `update.json` on the `download` branch, downloads a newer version, checks it, and installs it when the person leaves the app. Where Android wants a confirmation, the home screen offers the update instead.
- `play` has no updater and no network permission, because Google Play updates its apps and doesn't allow them to update themselves.

To publish a new version:

1. Raise `app.versionCode` and `app.versionName` in `gradle.properties`.
2. Commit and push the code.
3. Run `scripts/publish-update.sh "What changed"`.

The repository has to stay public, because the app reads `update.json` without signing in.

To let a Play Store release take over from installs made this way, choose to use your own app signing key when you create the app in Play Console, and give it the key used here.
