# AGENTS.md — Agpeya Android app

Instructions for AI coding agents working in this repository. They come from the owner's corrections and
decisions during the home-screen layout review sessions.

## Project at a glance

- Android app, Kotlin, Jetpack Compose, Material3. Package `com.mina.agpeya`.
- The main language is **Arabic, right to left**. English strings live in `values-en`.
- The home screen has many interchangeable designs: the enum `AppLayoutStyle` in
  `data/PrayerSettingsRepository.kt`, 0-based. The design number shown to people is index + 1.
- Home designs live in:
  - `LayoutScreens.kt`: shared pieces (`LayoutSpacing`, `rememberDaySchedule`, `LiveEventCard`) and the
    early designs (DAY_CLOCK, GOLD_NIGHT, IMMERSIVE, MINIMAL, PRAYER_BOOK, DASHBOARD, TODAY, ...).
  - `HomeSet1.kt`, `HomeSet2.kt`, `HomeSet3.kt`: the later designs.
  - `HomeKit.kt`: shared home building blocks (`HomeList`, `HourArt`, `Gap`, `HomeContext`, `HourStatus`).
- Day schedule logic is in `DaySchedule.kt`. The day starts at Prime (باكر), 06:00.
- Prayer gatherings (لقاءات الصلاة): `events/PrayerEvent.kt`, stored by `events/EventStore.kt` in a DataStore.

## Communication

- The owner writes in Arabic, often briefly. **Reply in Arabic.**
- «تمام» means accepted. «يحتاج تعديل» or a free-text note means change it.
- «اجمع خبراتك ... واعمل ليست اختار منها» means: propose a numbered list of improvements drawn from the
  earlier designs, then wait. The owner picks numbers, for example «طبّق 1 و3».
- Review **one design at a time**. Don't move to the next design until the owner says so.
- Before saying something works or looks right, take a screenshot and check it. If you checked your own work
  without a separate checker, say so.

## UI rules (decided in review)

- **Spacing:** use the `LayoutSpacing` tokens (Screen 16, Section 16, CardPadding 16, Item 12, Text 6,
  Bottom 32 dp). No new ad-hoc dp values where a token exists.
- **No scrolling by default.** A home design should fit one screen in portrait. Scroll only where the owner
  allowed it (for example the journey list in DAY_JOURNEY).
- **Prayer names must show in full.** Never cut off or ellipsize an hour's name. Make room for the longest
  name («صلاة نصف الليل - الخدمة الثالثة»).
- **Current-event card:** use the single shared `LiveEventCard(events, schedule, onOpenEvents, modifier,
  containerColor)`. It shows only «لقاء الآن: <title>» while a gathering is live, and **nothing** when none is.
  - Never write the words «متابعة اللقاءات» on it.
  - Never copy the card into a design. Every design calls the shared one.
  - A design may change only its colour (`containerColor`) and its position.
- **Highlights:** the current-hour highlight colour must contrast with the card or background behind it.
- **Image side:** in Arabic the picture sits on the left, in English on the right (follow the layout
  direction, don't hard-code it).
- **Orientation:** fix portrait first, then landscape. Designs 15, 16 and 17 currently lose their main
  picture or dial in landscape.

## Build, install, run

```bash
cd /c/Users/Mina/AndroidStudioProjects/Agpeya
JAVA_HOME="/c/Program Files/Android/Android Studio/jbr" ./gradlew.bat :app:installDebug -q
```

- The emulator is `Medium_Phone_API_37.0` (emulator-5554, portrait 1080x2160).
- Under Git Bash, set `MSYS_NO_PATHCONV=1` before `adb` commands.
- Relaunch the app: `adb shell am force-stop com.mina.agpeya; adb shell am start -n com.mina.agpeya/.MainActivity`.
- Screenshot: `adb exec-out screencap -p > <scratch>/name.png`. Keep screenshots in a scratch folder, never
  in the repo and never in `/tmp`.

## Driving the emulator

- Find buttons with `adb shell uiautomator dump` and tap the centre of their `bounds`. **Never tap blind
  coordinates.**
- Don't swipe while the review panel is expanded.
- Never type into the review panel's saved notes or decisions field.
- Changing emulator settings (orientation, time, locale) needs the owner's OK first.
- Test data that you create in the app (for example a test gathering) needs the owner's OK. Remove it when
  the review ends.

## Files and line endings

- `HomeSet1.kt`, `HomeSet2.kt`, `HomeSet3.kt` and `LayoutScreens.kt` use **CRLF**. `HomeKit.kt` uses **LF**.
  Keep each file's line endings. Multi-line text replacements on CRLF files can fail: match single lines or
  use a script that preserves CRLF.
- Never delete `docs/theme-catalog/themes.json` without the owner's approval.

## Temporary review code (remove at clean-up)

These exist only for the layout review and must not ship:

- `LayoutReviewPanel.kt`: the floating design switcher. It saves its drag offset in SharedPreferences
  `layout_review`.
- The `LayoutReviewPanel(...)` block in `MainActivity.kt`.
- `fun reviewLayout(...)` in `AgpeyaViewModel.kt`.
- The `layout_review` shared preference and any test gathering on the device.

## Git

- **Never commit or push unless the owner asks.**
- Follow the user-level `version-management` skill for every commit message, version question and build or
  release workflow change: the commit sections, the `Version impact` block and the version rules live there,
  not in this file.
- This project's files for it: `build/Get-Version.ps1` (version calculation; Gradle takes `versionName` from
  it), `.gitmessage` (commit template) and `.github/workflows/build.yml` (build only). `versionCode` is the
  first-parent commit count.
- Don't commit secrets: `keystore.properties`, `local.properties`, `firebase-events.properties`.
- The owner's email address is private. Never put it into anything shared or external.

## Known open issues

- BENTO (design 20): the «صلوات اليوم» counter shows «10 / 0».
- The review panel's saved position isn't clamped and once ended up off screen.
- Landscape layouts for designs 15, 16 and 17.
