# Handoff: Verse Alarm

Last updated 2026-12-26.

**Start here:** milestones 1 to 3 are built, and most of 4. The owner has a **Samsung** and has the test build installed ("Verse Alarm Test", 2026-12-26), but no real morning yet. The next step is the owner's sleep test (see milestone 1), not more features. If alarms get missed on their phone and that can't be fixed, stop the project.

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
| Puzzle | Tap words from a word bank, no typing | Owner, 2026-12-26, after trying it |
| Building past milestone 1 before the sleep test | The owner asked to "go as far as you can". Milestone 1 is its own commit, and any alarm can use a plain Stop button | Claude's reading, 2026-12-24 |
| Look | Colours and typeface from Verses | Claude, not yet reviewed |
| Order of blanks | Filled in reading order, one highlighted at a time | Claude, not yet reviewed |
| Two alarms in a morning | Only the first finished verse of a day counts, whichever verse it is | Claude, not yet reviewed |
| Skip the next ring, and review learned verses | Built after the owner picked them from a list | Owner, 2026-12-26 |
| Review gaps | 7 days, then 2.5 times longer after a clean review, 1.2 times after 1 or 2 mistakes, back to 2 days after 3 mistakes or help. At most a year, never two mornings in a row | Claude, not yet reviewed |
| Not now | Backup to a file, and adding your own verses. Offered on 2026-12-26 and not picked | Owner |
| Volume keys while ringing | Turn it down for 20 seconds, like a tap. They can't mute it | Claude, not yet reviewed |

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
- Learned verses come back for review at level 4. See `verseFor` in `puzzle/Progress.kt`.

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
- **Battery savers.** Xiaomi, Oppo, Vivo and Samsung can stop background apps. Setup needs a step for unrestricted battery and Autostart. Giantless's README has tested wording. On Samsung, Phone check opens the "Never sleeping apps" list with a link from [Samsung's documentation](https://developer.samsung.com/mobile/app-management.html), and falls back to the app's settings.
- **Force stop.** Assume no alarm rings after the user force-stops the app until it's opened again. Say so in the app's help.
- **Daylight saving.** The Philippines doesn't have it, but travelers do. Test a skipped hour and a repeated hour.

### Reuse from Verses
Clone `https://github.com/shwwwna/verses` (public).
- `data/bible/{kjv,web}/<book>.json`: `{ name, chapters: [[verse, ...], ...] }`. WEB poetry has `\n` inside verses. The Psalms file is named and titled "Psalms", while references say "Psalm".
- `data/songs.json`: 320 songs, 317 with a single passage. In KJV, 89 are 30 words or fewer and 196 are 45 or fewer. **Start the default list with those 89.** Split longer passages by verse.
- `js/memory.js`: `tokenize()` keeps "LORD'S" and "burnt-offering" whole, and `fold()` ignores case and accents. Port both to Kotlin, and port their tests from `tests/memory.test.mjs`.
- `schedule()` in the same file is the spaced review logic. Reviews here use its growth rates, without the per-verse ease.

Write a small script that builds `app/src/main/assets/verses.json` from those files. Don't ship the whole Bible in version 1.

### Layout
```
app/src/main/kotlin/com/bysnstudio/versealarm/
  alarm/    Alarm.kt decides when to ring (pure). Scheduler asks Android. Ringer runs one ring: sound, volume, limits
  puzzle/   Words, blanks, word bank, levels (pure)
  data/     Alarms and progress in device-protected storage, verses, copied sounds, phone checks
  ui/       Screens, which take plain data and callbacks so tests can render them
```
How a ring survives trouble:
- **Order in `Ringer.start`:** sound, then vibration, then everything else. The verse loads on another thread, and after 5 seconds or any error it becomes a plain Stop button.
- **Crash while ringing:** it rings again within seconds, with a plain Stop button.
- **Process killed:** a backup alarm, always about a minute ahead, brings the ring back.
- **Phone off or restarting at the time:** rings late if under 15 minutes, otherwise a "missed alarm" notification.
- **Phone's alarm volume:** set to the alarm's level while ringing, then put back.
- **Chosen sounds:** copied into the app when picked, so they play before the first unlock.
- **Proof:** `data/RingLog.kt` records when each alarm was due and how late it rang, or that it didn't. Phone check shows the last 10. Snoozes and test alarms aren't recorded.

Keep "when does this alarm ring next" and the puzzle rules free of Android code, so they can be tested without a phone.

### Design
Colours and Atkinson Hyperlegible come from Verses; see `ui/Theme.kt`. Constraints: usable with sleepy eyes, so large type, few choices and word tiles at least 56dp tall. The ring screen is dark, to avoid a flash of white at 6am. Avoid the default Material purple look.

## Build and test
Same toolchain as [Giantless](https://github.com/shwwwna/giantless), the owner's screen-time app (its code and README still say "Unscroll"): Android Gradle Plugin 8.13.2, Gradle 8.14.3, Kotlin 2.2.21, Android SDK 36, JDK 17 or newer.

```bash
scripts/setup-android-sdk.sh          # Linux or a cloud session, once
./gradlew :app:assembleDebug          # APK in app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest      # unit and screen tests, no phone needed
```

- **Library versions are pinned on purpose.** The newest Compose needs SDK 37 and Android Gradle Plugin 9.1 or later. Upgrade them together or not at all.
- **Cloud sessions:** Maven Central sometimes throttles shared addresses, and Gradle reports "Could not find ..." for libraries that exist. Point Gradle at Google's mirror, `https://maven-central.storage-download.googleapis.com/maven2/`, in `~/.gradle/init.d/`. Use a `beforeSettings` block, so it's tried before Maven Central. Don't commit that.
- **Network:** cloud sessions need `dl.google.com` allowed. The owner allowed it in the Default environment on 2026-12-26.
- **No emulator** in Claude's cloud sessions (no hardware virtualization, checked 2026-12-24). Anything that needs a device has to be tried on the owner's phone. List what wasn't tested, every time.

## Releasing
- Copy Giantless's setup: `keystore.properties` (never committed), `.github/workflows/release.yml`, and a version tag that publishes the APK.
- Create the signing key once and back it up. Losing it means users must uninstall to update.
- **Sideloading rules are changing.** Google's developer verification started on 2026-09-30 in Brazil, Indonesia, Singapore and Thailand, and Google says it will expand to all apps on certified Android devices worldwide in 2027. A free limited account covers up to 50 devices without a government ID. Check the current state before sharing a download link. [Details](https://developer.android.com/developer-verification)

## Status
- 2026-12-24: milestones 1 to 3 built. From milestone 4: icon, phone check screen, empty and error states, release workflow. Tests run on Robolectric, which imitates Android.
- 2026-12-26: skipping rings, reviews, the ring log and the Samsung step added. 91 tests pass.

**Not tested, needs a phone:**
- Whether "Open the list" in Phone check opens Samsung's Never sleeping apps page.
- Ringing with the screen off, in Do Not Disturb, after a reboot before unlocking, after an app update, and after an hour lying still.
- How it sounds and vibrates, and the drop to vibration only during a call.
- The puzzle opening over the lock screen, and the pop-up when the phone is in use.
- TalkBack. Labels and the confirm step are tested, but nobody has listened to it.
- Finishing level 1 one-handed in under a minute.
- The phone's own sound picker, and the settings pages that Phone check opens.
- The release workflow. It needs the signing key first.

**Left in milestone 4:** the phone tests above, the signing key, the first tagged release.

## Waiting on the owner
0. The sleep test: 7 mornings alongside your normal alarm.
1. The Samsung model and Android version, if something misbehaves.
2. On the Samsung: does a test alarm open the verse over the lock screen, and does "Open the list" open Never sleeping apps? Asked 2026-12-26, not tried yet.
3. Default translation: KJV, as in Verses?
4. The permanent signing key (README, Publishing a release). Test builds install as a separate app, so they never clash with the released one. Each cloud session signs them with a new debug key though, so a test build from another session says "App not installed" until the old Verse Alarm Test is removed, along with its alarms and progress.
