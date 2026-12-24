# Verse Alarm

An Android alarm clock that stops when you fill in the missing words of a Bible verse.

> **Status:** not built yet. This repo holds a starter app that compiles and the plan in [HANDOFF.md](HANDOFF.md).

## Build

Needs JDK 17 or newer.

```bash
scripts/setup-android-sdk.sh          # Linux, once: installs the Android SDK
./gradlew :app:assembleDebug          # APK in app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest      # tests, no phone needed
```

On a Mac or Windows, open the folder in Android Studio instead. It installs the SDK for you.
