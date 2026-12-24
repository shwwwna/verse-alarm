# Handoff: Verse Alarm

Last updated 2026-12-24.

**Start here:** milestone 1 is built but has never run on a phone. Get the owner's sleep-test results (see Status) before starting milestone 2.

## What it is
An Android alarm clock that stops ringing when you fill in the missing words of a Bible verse. The verse gets harder as you learn it.

Sister project: [Verses](https://github.com/shwwwna/verses), the owner's web app for memorizing scripture songs. It has the Bible text, passage list and memorization logic to reuse.

## Decisions
| Topic | Decision | By |
|---|---|---|
| Idea, own repo | Alarm dismissed by completing a verse | Owner, 2026-12-24 |
| Tech | Native Kotlin and Jetpack Compose, Android only | Claude, not yet reviewed |
| Data | On the phone. No account, no internet permission | Claude, not yet reviewed |
| Translations | KJV and WEB. Both are public domain and already in the Verses repo | Claude, not yet reviewed |
| No ESV | Verses fetches ESV from an API with a key and a 500-verse storage cap. An alarm has to work offline | Claude, not yet reviewed |
| Application ID | `com.bysnstudio.versealarm`. It can't change after the first release without users reinstalling | Claude, not yet reviewed |
| Puzzle | Tap words from a word bank, no typing | Claude, not yet reviewed |
| Alarm sound | The phone's default alarm sound, bundled chime as fallback. No ringtone picker yet | Claude, not yet reviewed |
| Volume | Set per alarm. The phone's alarm volume is raised while ringing and put back after | Claude, not yet reviewed |
| Two alarms at once | The newer one replaces the older, including its pending snooze | Claude, not yet reviewed |

## How it should work

### Ringing
1. The alarm fires. Sound and vibration start **before** the verse loads, so a bug in the puzzle can never cause a silent alarm.
2. The puzzle opens full screen over the lock screen. If the phone is already unlocked and in use, Android shows a pop-up notification instead. Tapping it opens the puzzle.
3. Volume climbs from quiet to the chosen level over 30 seconds. It drops while you're tapping words and returns after 20 seconds without a tap.
4. The last correct word stops the alarm and shows the full verse with its reference.

### The puzzle
- Blanks are a fixed number, not a percentage. The typical passage in Verses is about 40 words, so hiding 75% would mean 30 blanks at 6am.
- Levels: 3, 5, 7, then 9 blanks. Hide longer words first, so the blanks aren't all "and" and "the".
- The word bank holds the missing words plus 2 decoys from other verses. If a word is missing twice, either tile fits either blank.
- A wrong tap shakes the tile. Nothing resets.
- Up a level after 2 mornings without a mistake. Down a level after 3 or more mistakes, or after using help.
- A verse is learned after 2 clean mornings at level 4. Then the next verse in the list starts.

### Ways out (required, not optional)
The alarm must be annoying to skip, never impossible.
- **Snooze:** 5 minutes, at most twice.
- **Help:** after 5 wrong taps or 2 minutes, a button shows the missing words. You still tap them in.
- **Stop without finishing:** always on screen. Hold for 10 seconds. With TalkBack on, make it a normal button with a confirmation.
- **Puzzle fails to load:** show a plain Stop button.
- **Nobody responds:** stop after 15 minutes, post a "missed alarm" notification, keep the next alarm scheduled.
- **During a phone call:** vibrate only.
- Never block Home, calls or the power button.

### Not in version 1
Accounts, sync, ESV, typing or speaking the verse, streaks, music from Spotify, sleep tracking, iPhone.

## Milestones
Each ends with an APK the owner can install.

1. **An alarm that rings.** Create, edit, repeat by weekday, snooze, plain Stop button.
   Done when it rings with the screen off, in Do Not Disturb (unless alarms are silenced there too), after a reboot before unlocking, after an app update, and after an hour of the phone lying still. Then the owner uses it for 7 mornings **alongside their normal alarm**. If it misses one on their phone and that can't be fixed, stop the project here.
2. **The puzzle.** Word bank, levels, help, every way out above.
   Done when it can be finished one-handed in under a minute at level 1, and the blank and level rules have unit tests.
3. **Verses and progress.** Pick a verse, KJV or WEB, see what you're learning and what you've learned.
4. **Release.** Icon, battery setup screen, empty and error states, TalkBack pass, signed APK.

## Technical notes

### Permissions and Android rules
Checked against Google's documentation on 2026-12-24.

| Need | Use | Why |
|---|---|---|
| Ring on time | `AlarmManager.setAlarmClock()` | The system never adjusts its time and leaves low-power mode to deliver it. [Alarms](https://developer.android.com/develop/background-work/services/alarms) |
| Permission for that | `USE_EXACT_ALARM`, plus `SCHEDULE_EXACT_ALARM` with `maxSdkVersion="32"` | The first is granted automatically, on Android 13 and up. The second covers Android 12. |
| Keep ringing | Foreground service, type `systemExempted`, with `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_SYSTEM_EXEMPTED` | Allowed for apps holding an exact alarm permission. [Service types](https://developer.android.com/develop/background-work/services/fgs/service-types) |
| Sound | `AudioAttributes.USAGE_ALARM` | From Android 17, background audio fails **silently** unless a foreground service is running and the app holds the exact alarm permission and plays as an alarm. [Android 17](https://developer.android.com/about/versions/17/behavior-changes-all) |
| Show over lock screen | `USE_FULL_SCREEN_INTENT`, `setShowWhenLocked`, `setTurnScreenOn` | Users can revoke it, so check `canUseFullScreenIntent()` on Android 14 and up. [Limits](https://source.android.com/docs/core/permissions/fsi-limits) |
| Survive a reboot | Reschedule on `LOCKED_BOOT_COMPLETED` and `BOOT_COMPLETED` | All alarms are cleared at shutdown. |
| Ring before first unlock | `directBootAware="true"` on the receivers, service and ring screen, and data in `createDeviceProtectedStorageContext()` | Normal app storage is locked until the first unlock. [Direct Boot](https://developer.android.com/privacy-and-security/direct-boot) |
| Stay correct | Reschedule on `TIME_SET`, `TIMEZONE_CHANGED` and `MY_PACKAGE_REPLACED` | Clock changes, travel and updates. |

### Traps
- **Ringtones before unlock.** The user's chosen ringtone may be unreadable until the first unlock. Bundle one sound in `res/raw` as a fallback, and record its license in the README.
- **Battery savers.** Xiaomi, Oppo, Vivo and Samsung can stop background apps. Setup needs a step for unrestricted battery and Autostart. Giantless's README has tested wording.
- **Force stop.** Assume no alarm rings after the user force-stops the app until it's opened again. Say so in the app's help.
- **Daylight saving.** The Philippines doesn't have it, but travelers do. Test a skipped hour and a repeated hour.

### Reuse from Verses
Clone `https://github.com/shwwwna/verses` (public).
- `data/bible/{kjv,web}/<book>.json`: `{ name, chapters: [[verse, ...], ...] }`. WEB poetry has `\n` inside verses. The Psalms file is named and titled "Psalms", while references say "Psalm".
- `data/songs.json`: 320 songs, 317 with a single passage. In KJV, 89 are 30 words or fewer and 196 are 45 or fewer. **Start the default list with those 89.** Split longer passages by verse.
- `js/memory.js`: `tokenize()` keeps "LORD'S" and "burnt-offering" whole, and `fold()` ignores case and accents. Port both to Kotlin, and port their tests from `tests/memory.test.mjs`.
- `schedule()` in the same file is the spaced review logic. Leave it for version 2.

Write a small script that builds `app/src/main/assets/verses.json` from those files. Don't ship the whole Bible in version 1.

### Suggested layout
```
app/src/main/kotlin/com/bysnstudio/versealarm/
  alarm/    Scheduler, receivers, RingService, RingActivity
  puzzle/   Tokens, blanks, word bank, levels (pure Kotlin, unit tested)
  data/     Alarms and progress in device-protected storage, verse loading
  ui/       Alarm list, editor, ring screen, verses, setup
```
Keep "when does this alarm ring next" and the puzzle rules free of Android code, so they can be tested without a phone.

### Design
Not decided. Constraints: usable with sleepy eyes, so large type, few choices and word tiles at least 56dp tall. The ring screen is dark, to avoid a flash of white at 6am. Avoid the default Material purple look.

## Build and test
Same toolchain as [Giantless](https://github.com/shwwwna/giantless), the owner's screen-time app (its code and README still say "Unscroll"): Android Gradle Plugin 8.13.2, Gradle 8.14.3, Kotlin 2.2.21, Android SDK 36, JDK 17 or newer.

```bash
scripts/setup-android-sdk.sh          # Linux or a cloud session, once
./gradlew :app:assembleDebug          # APK in app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest      # unit and screen tests, no phone needed
```

- **Library versions are pinned on purpose.** The newest Compose needs SDK 37 and Android Gradle Plugin 9.1 or later. Upgrade them together or not at all.
- **Cloud sessions:** Maven Central sometimes throttles shared addresses, and Gradle reports "Could not find ..." for libraries that exist. Point Gradle at Google's mirror, `https://maven-central.storage-download.googleapis.com/maven2/`, in `~/.gradle/init.d/`. Don't commit that. The mirror has to replace Maven Central in the repository list (clear and re-add in `settingsEvaluated`); adding it after does not help.
- **No emulator** in Claude's cloud sessions (no hardware virtualization, checked 2026-12-24). Anything that needs a device has to be tried on the owner's phone. List what wasn't tested, every time.

## Releasing
- Copy Giantless's setup: `keystore.properties` (never committed), `.github/workflows/release.yml`, and a version tag that publishes the APK.
- Create the signing key once and back it up. Losing it means users must uninstall to update.
- **Sideloading rules are changing.** Google's developer verification started on 2026-09-30 in Brazil, Indonesia, Singapore and Thailand, and Google says it will expand to all apps on certified Android devices worldwide in 2027. A free limited account covers up to 50 devices without a government ID. Check the current state before sharing a download link. [Details](https://developer.android.com/developer-verification)

## Status
- 2026-12-24: repo set up.
- 2026-12-24: milestone 1 built (0.1.0, debug APK). Unit and Robolectric tests pass and lint reports no errors. Nothing has been run on a phone.
- The debug signing key was made in a cloud session and sent to the owner as `debug.keystore`. Put it at `~/.android/debug.keystore` before building, or the new APK won't install over the old one.

### Sleep test (owner, on the phone)
- [ ] Rings with the screen off, over the lock screen
- [ ] Rings in Do Not Disturb with alarms allowed
- [ ] Rings after a reboot, before unlocking
- [ ] Still set, and rings, after installing the APK again over itself
- [ ] Rings after an hour lying still
- [ ] Unlocked and in use: pop-up notification appears and opens the ring screen
- [ ] During a call: vibrates only
- [ ] 7 mornings alongside the normal alarm, none missed

## Waiting on the owner
None of these block milestone 1.
1. Phone brand and Android version. This decides the battery setup steps.
2. Is the word bank right, or would you rather type first letters, as in Verses?
3. Default translation: KJV, as in Verses?
