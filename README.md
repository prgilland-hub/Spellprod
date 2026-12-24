# Spelling Practice

An Android app that helps children practice their school spelling words. A grown-up photographs the word list, checks the words, and the child practices them in steps:

1. One letter missing
2. Several letters missing
3. Only the first letter shown
4. Only the spoken word

Two correct answers in a row move a word up a step, and a miss moves it back one. A word is mastered after two correct answers in a row at step 4. These numbers are at the top of `core/src/main/kotlin/com/spellingpractice/core/Practice.kt`.

Everything stays on the device. The app has no network permission.

## Layout

- `core`: practice rules, photo text cleanup and saved data. Plain Kotlin with no Android code.
- `app`: screens, speech, recording and photo reading (ML Kit, on the device).

## Build

You need JDK 17 or later and the Android SDK.

    ./gradlew :core:test :app:testDebugUnitTest
    ./gradlew :app:connectedDebugAndroidTest   # photo reading, needs a device or emulator
    ./gradlew :app:assembleRelease

A release build is signed only if `keystore.properties` exists in the top folder, with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`. Android only installs an update over the existing app if both are signed with the same key, so keep that key safe and out of this repository.
