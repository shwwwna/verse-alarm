# Verse Alarm

An Android alarm clock that stops when you fill in the missing words of a Bible verse.

> **Status:** milestone 1 (an alarm that rings) is built and waiting for a test on a real phone. The verse puzzle is not built yet. The plan is in [HANDOFF.md](HANDOFF.md).

## Build

Needs JDK 17 or newer.

```bash
scripts/setup-android-sdk.sh          # Linux, once: installs the Android SDK
./gradlew :app:assembleDebug          # APK in app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest      # tests, no phone needed
```

On a Mac or Windows, open the folder in Android Studio instead. It installs the SDK for you.

## Sound

The alarm plays the phone's default alarm sound. If that can't be read, it plays `res/raw/fallback_alarm.wav`, a chime generated for this project, so it carries no third-party license.

Android can't ring an alarm for an app that has been force-stopped. Open the app once to set the alarms again.
