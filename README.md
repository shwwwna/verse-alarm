# Verse Alarm

An Android alarm clock that stops when you fill in the missing words of a Bible verse. The verse gets harder as you learn it.

> **Status:** built and tested on a computer, **not yet on a phone**. Keep your usual alarm on as well until it has rung for you 7 mornings in a row.

## What it does

- **Alarms:** once or by weekday, with a snooze of 5 minutes, at most twice. The sound starts quiet and climbs for 30 seconds.
- **The verse:** tap the missing words in order. 3, 5, 7, then 9 blanks. Two mornings without a mistake move you up a level. Two at the top level and the verse is learned.
- **Ways out:** help after 5 wrong taps or 2 minutes, and holding for 10 seconds always stops it. You can also give any alarm a plain Stop button.
- **508 passages**, in KJV and WEB, from the [Verses](https://github.com/shwwwna/verses) song list.
- **Private:** no account, and no internet permission.

## Before you rely on it

1. Install the APK and open **Phone check**. Fix everything it lists.
2. Tap **Ring a test alarm** and lock the phone.
3. On Xiaomi, Samsung, Oppo, Vivo and similar phones, also allow **Autostart** in the app's settings.

It can't ring if the phone is off, or after **Force stop** in Android's settings until you open the app again.

## Build

Needs JDK 17 or newer.

```bash
scripts/setup-android-sdk.sh          # Linux, once: installs the Android SDK
./gradlew :app:assembleDebug          # APK in app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest      # tests, no phone needed; screenshots in app/build/screenshots/
./gradlew :app:lintDebug
```

On a Mac or Windows, open the folder in Android Studio instead. It installs the SDK for you.

Two files in the app are generated. Run these again only to change them:

```bash
scripts/build_verses.py path/to/verses   # assets/verses.json, from a clone of the Verses repo
scripts/make_bell.py                     # res/raw/bell.wav
```

## Publishing a release

Do this once, and **back up the key**. If it's lost, everyone has to uninstall to update.

```bash
keytool -genkeypair -keystore release.jks -alias versealarm -keyalg RSA -keysize 4096 -validity 10000
```

Use the same password for the key and the keystore. Add two repository secrets on GitHub: `ANDROID_KEYSTORE_BASE64` (the output of `base64 -w0 release.jks`) and `ANDROID_KEYSTORE_PASSWORD`.

For each release, raise `versionCode` and `versionName` in `app/build.gradle.kts`, then push a tag such as `v0.1.0`. GitHub tests, builds and publishes `VerseAlarm.apk`.

## Credits

- Bible text: King James Version and World English Bible, both public domain.
- Typeface: Atkinson Hyperlegible Next, [SIL Open Font License](licenses/AtkinsonHyperlegibleNext-OFL.txt).
- The bell sound, icons and drawings were made for this app.
