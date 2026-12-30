# Grand Tap v1: a launcher for people who barely see

## Goal

A free, open-source Android launcher for elderly people with very low vision. The main screen has a huge clock on top and six huge tiles below, and a screen on either side of it has eight more. A tile calls a person or opens an app. Priorities, in order: reliable, extremely large, simple, good-looking.

Two roles are used throughout:

- **User**: the person with low vision. Only ever sees the home screen and the call countdown.
- **Helper**: a relative who sets the phone up. The only one who opens settings.

## Design Decisions

Agreed with the owner:

| # | Topic | Decision |
|---|---|---|
| 1 | Audience | Public and free, open repository. First tested on one real phone. No personal data in the repository |
| 2 | Tap | One tap acts at once, with vibration and speech. Calls first show a full-screen "Cancel" for 3 seconds |
| 3 | Speech | System `TextToSpeech`, offline, no AI. Can be turned off in settings; the cancel screen stays either way |
| 4 | Tiles | Six configurable tiles on the main screen and eight on each side screen, each a person (calls), an app (opens), the list of all apps, the regular phone, the flashlight or the settings. A new phone starts with a layout of its own |
| 5 | Header | Clock, next alarm, battery, plus missed calls from known contacts only |
| 6 | Settings access | A tile, at the bottom right of the right screen to start with, opens them at once. In reserve: hold the clock for 5 seconds, then type three digits shown on screen. No PIN |
| 7 | Look | Two themes, switched in settings: bright tiles on black, dark tiles on white. Solid symbols in the colour of the label |
| 8 | Side screens | One left and one right of the main screen, opened by a swipe. One more row of tiles takes the place of the clock there. Clock, battery and missed calls stay on the main screen only |
| 9 | Regular phone | A tile opens the home screen that came with the phone, for somebody who helps, as in a bank. The Home button leads there too until the icon of Grand Tap is tapped |
| 10 | All apps | A tile opens a list of every app in large letters, scrolled by a finger. Eight rows on the screen to start with, to be tuned on the real phone |
| 11 | First tiles | Calls and SMS, camera and flashlight, regular phone and all apps; the settings on the right screen. The helper can go back to them |

Chosen as defaults, open to correction:

- Name `Grand Tap`, `applicationId` `dev.kalugaman.grandtap` (cannot change after the first release), MIT licence.
- Android 8+ (`minSdk 26`), phones only, the home screen in portrait only. Interface in English and Russian: the first of the phone's languages that the app knows, otherwise English.
- The black theme is the default.
- Kotlin, Jetpack Compose, a single `:app` module. No Google Play Services, analytics or network permission.

## Behaviour

### Home screen

- The header takes about a quarter of the height, the 2 × 3 grid takes the rest. The status bar is hidden.
- Text is sized to fill its space, not by the system font scale, so a system setting can never break the layout.
- A person tile shows a photo with the name on a coloured strip; without a photo, a silhouette. An app tile shows the app icon and its label.
- Every tile that a new phone starts with, or gets in place of one of them, shows a symbol of our own instead: one solid shape in the colour of the label. The icons of the phone come in any colour, so nothing ensures that they stand out from the tile. A coloured symbol with a black outline, a white one, a double outline and an outline on black were tried in a mockup. Once blurred as for a visual acuity of 0.05, the solid shape kept the most contrast in both themes: a thin outline melts into its filling. The blur says nothing about blind spots or glare.
- An app gets the symbol when it is the one that a new phone would get for calls, SMS, the camera, the magnifier or the gallery. That is looked up when the tile is drawn, so a phone that was set up before has the symbols too. Any other app, also a second camera, keeps its own icon, and so does every app in the list of all apps.
- Labels are editable, because "Anya" fits and a full contact name does not.
- The screen never turns: tiles are found by their place. Android Lint discourages this because of tablets, so the home activity carries the one exception to the rules, approved by the owner.
- A long press on a tile is a tap like any other, because slow fingers stay longer; it never edits the tile. On the main screen Back does nothing. Repeated taps within one second are ignored, and so are taps in the first second after the screen appears: those were meant for the screen before it.
- An empty tile is blank and inert: tiles are filled only in the settings. While there is no tile at all, because the helper has cleared them, one huge "Set up" button stands in their place, because nobody would guess the hold on the clock. It leads to the digits, as the hold does.
- A tile never shows the picture of the one that was in its place before, not even while its own is loading.

### First tiles

- A phone on which nothing was ever changed gets its tiles before the home screen appears for the first time. From left to right, top to bottom: "Calls", "SMS", "Camera", "Flashlight", "Regular", "Apps". The left screen stays empty, and the right one has "Settings" at the bottom right.
- "Calls" and "SMS" open the apps that the phone uses for them, and no other: many a messenger offers to send an SMS too. For the camera and the gallery, an app that came with the phone goes before one that was installed later. The place of an app that the phone does not have stays empty.
- A phone without a light gets the magnifier instead of the flashlight, and without that the gallery. Android has no name for a magnifier, so it is known by the name of its package.
- "Reset the tiles" in the settings brings all three screens back to this, after a question, because the people have to be chosen again. The theme and speech stay.

### Flashlight

- The app switches the light itself: on most phones the flashlight is no app, only a button in the notification shade. That needs no permission.
- A tap turns the light on or off, whoever turned it on, and the app says "Flashlight on" or "Flashlight off". When there is no light, or the camera is in use, "The flashlight does not work" is shown and spoken for 3 seconds.
- The light stays on when the phone falls asleep: the user may need it for longer than the screen stays on.

### Side screens

- A side screen opens once the helper has filled a tile on it. Until then a swipe towards it does nothing, and without any side screen the home screen does not look for swipes at all. If the last tile is cleared while the screen is open, the main screen takes its place.
- It has four equal rows of two tiles, and the lower three lie beside those of the main screen. The tiles are as large as there, or up to 5 dp lower on a phone with a tall camera cutout. The owner prefers the row on top to the "Home" button that was there first. A phone that was set up with that button keeps its six tiles in their places and colours, and the row above them is empty.
- One finger turns the screen as soon as it has crossed a sixth of the width, and further sideways than up or down: a thumb moves in an arc. The turn does not wait for the finger to lift, because TeamViewer often does not tell of the lift before the next touch, and the screen stood halfway until then. What the finger does after a turn counts for nothing, so a turn cannot be taken back by moving back. Known limit: most of the swipes that follow a turn over TeamViewer do not reach the phone, on the home screen of Samsung either; its Back button leads back to the main screen. Speed does not count, because a trembling finger is quick. Up to 40 dp to the side is still a tap; in between nothing happens, or a weak swipe would call. That holds for every finger while the thumb that holds the phone rests on the glass, and a later tap still counts. The stock pager was rejected: it turns at a short, quick slip and loses a tap that slides by 10 dp.
- The screen goes with the finger, and the next one comes in beside it, because otherwise nobody would know before the turn that a screen can turn. It starts to move only after the 40 dp, so a screen that moves means that nobody will be called, and goes twice as fast as the finger until it has caught up with it at 80 dp. After a sixth of the width the screens slide to their places in 0.3 seconds. A finger that lifts before that was a weak swipe, and they slide back. Where there is no screen on that side, or while a second finger is on the glass, nothing moves. A screen that only passes by takes no taps, and a screen reader does not see it. Where the animations of the phone are switched off, the screen still goes with the finger, and then changes at once. Back and the actions of a screen reader change it at once too.
- A turn is a tap like any other: it buzzes, it is ignored within a second of another tap, and in the second after it the new tiles ignore taps. That second begins anew when the finger lifts, because a slow one may rest on the glass for longer. A swipe that is ignored slides back.
- No place has the same colour on two screens, because the user may not have noticed the swipe: the yellow tile at the top left is always the same person. A side screen has two of the six colours twice, never in rows next to each other.
- Every way leads back to the main screen: a swipe in either direction, the Home button of the phone, Back, and the phone falling asleep. So does everything that a tile there starts: an app, a call, a cancelled call, a notice. Whoever was lost would otherwise find the same wrong person at the second try.
- The app says "Left screen", "Right screen" and "Main screen", also when a tile has led back: after "Cancelled" in the same phrase, after a notice, and after a call only once it is over: Android comes back to the home screen for a moment before it shows a call, and nothing may be said into that. It says nothing when the phone falls asleep.
- On the screen of a missed call a swipe neither calls back nor closes, once there is a side screen: who has learned to swipe may try to get away with it.
- A screen reader says the name of the screen, and offers the side screens as actions of the main one, and the main one as an action of theirs; two fingers swipe as well. Known limit: its focus may land on the tile in the old place instead of the first one.
- A swipe may start at the very edge, where the phone would take it for Back. Android allows this over the whole height only to the default launcher; otherwise the edge is Back, which leads to the main screen too.

### All apps

- The list is one more page of the home screen, in the colours of the theme: "Home" on top, in the first colour of the theme as on the page with the digits, and eight rows with an icon and a name below. Fewer rows would not make long names larger, because those are as wide as the screen. A name of more than 12 letters is broken into two lines at a space; a single long word stays whole.
- A finger that slides up to 24 dp still taps; the usual 8 dp would take a trembling tap for the start of a scroll. The page does not turn by a swipe: a thumb that scrolls moves sideways too.
- "Home", Back, the Home button and the phone falling asleep lead to the main screen, and so does an app that was opened from the list.

### Regular phone

- The helper puts it on a tile. A tap first asks "Open the regular phone?", with a huge green "Open" and a grey "Close": after a tap by accident the user would be lost among small icons. The question does not tell the way back, neither spoken nor written: the helper explains it beforehand. The question behaves as the one about a missed call does, and closing it leads to the main screen.
- It opens the home screen that came with the phone, not another one that was installed later, and only without such a one any other. Nothing changes in the settings of Android: Grand Tap stays the default launcher and sends the Home button on.
- From then on the Home button leads there too, also after the phone has slept, until somebody taps the icon of Grand Tap. After that it leads to the tiles again.
- Known limit: when the helper forgets that tap, neither the Home button nor a sleep brings the tiles back, and the user would have to find a small icon. A Home button that always leads to the tiles was rejected, because the helper needs it to get around. So the icon should have a good place on the other home screen beforehand. It is as bright and simple as it can be: four tiles that reach its edge.
- A sleep changes nothing, because Grand Tap cannot rely on it. After about a minute in the background Android freezes the app, and tells it of the sleep only when the Home button has been pressed already. Nor can Grand Tap come back by itself: from Android 10 on, Android takes the launcher that was opened last for the home app, and 10 seconds later it stops the others from opening themselves.
- That the regular phone is open is kept only in memory: after a crash, a restart of the phone, or when Android needs the memory, the Home button leads to the tiles.

### Header

- Below the clock stand the next alarm and the battery. The alarm took the place of the weekday, which is only said now; a screen reader finds it on the clock. The mockup had also shown a row of its own for it, all three in one row, and the alarm beside the clock.
- Tapping the clock, the battery or the warning speaks the time, the weekday, the battery level, whether the phone is on the charger, when the next alarm rings and who was missed. Only the alarm and a missed call have a tap of their own. A screen reader is offered only the hold on the clock, because it reads all of it by itself.
- The battery icon stands upright: a lying one takes the width that the alarm needs.
- While the phone is on the charger, a lightning nearly as tall as the battery stands between the icon and the level.
- The app says "The phone is charging" when the charger is connected and "Charger disconnected" when it is taken off, but only on the main screen, a side screen and the list of all apps, also under the notification shade. Behind another app, with the screen off, or during a countdown, a question or a notice it says nothing, also not later: the owner chose this over speaking at any time. A loose plug has to hold for a second first.
- At 20% or less and not charging, the header turns red (`#B00000`, white text) and shows "Charge the phone" in a second row, below the alarm and the battery.
- A missed call takes the same second row, with a missed-call icon and the name. There is no "Missed:" word: the mockup showed that it leaves no room for the name. A name of more than 14 letters is cut to its first words; the whole name is spoken and stands on the countdown.
- A missed call is white on red (`#B00000`), so that nobody takes it for the alarm above it. On the red header a white edge sets it off.
- The clock gives up the height for the second row, about a third of its own, because the tiles are found by their places and must not move.
- If both happen, the second row shows the missed call and the header is still red.
- Tapping a missed call opens a screen that shows and says who called and when: "Missed call: Anya. Today, 14:35". Below are two huge buttons, a green "Call back" and a grey "Close" in the place where the countdown has "Cancel". There is no "called" with a name: in Russian it would need the person's gender.
- "Call back" starts the normal call countdown, because a slip of the finger is easier to cancel than a call that has begun. It calls the number that called, as it is saved in the contacts. A person on a tile appears with the name and the photo of the tile, whichever of their numbers called.
- Taps are ignored for a second after the second row has appeared, changed or gone: the finger may be on its way to what was there before.
- Back, the Home button and a minute without a choice lead back to the tiles, and the missed call stays.
- When a closed call cannot be saved, for example because the phone is full, "Cannot close" is shown and spoken for 3 seconds.
- A missed call disappears once the user closes it, calls back, has a later answered call with that person, on any of their numbers, or 24 hours pass. Closing it also settles the earlier ones of that person. Only the most recent one is shown; once it is dealt with, the one before it follows. A declined call is not a missed one. Calls from before installation are ignored.

### Next alarm

- The button shows an alarm clock and the time of the next alarm, or "Set" («Установить») when there is none. It has the colours of the header reversed, so that it looks like a button in both themes and on red.
- An alarm that is a day or more away has its weekday before the time, and one that is a week or more away its date: at six in the morning a mere "7:00" would promise an alarm in an hour.
- It is said as "Alarm tomorrow at 7:30", for a later day "Alarm: Monday, 4 January, 7:30", and without one "No alarm is set".
- A tap opens the list of alarms in the clock app that came with the phone, where they are set for now. A large screen of our own may take its place later.
- Known limit: Android tells when the next alarm rings, but not only for the clock app. A reminder that another app has set as an alarm is shown too.

### Call countdown

- Full screen: photo, name, and a "Cancel" target that covers the whole screen.
- Touches in the first second are ignored so that a trembling second tap does not cancel. The 3 seconds start after that. Then a finger cancels when it lands, not when it lifts, and the app says "Cancelled". With TalkBack on, the app is silent, so "Cancelled" is shown for 3 seconds and TalkBack reads it; the same goes for "Closed" after a missed call.
- Leaving the screen, pulling down the notification shade, locking the phone or pressing Back cancels. A call never starts from the background or behind another window.
- Once the call is placed, the name stays on the screen without "Cancel" until the phone shows the call, for 3 seconds at most: the tiles would look like a cancelled call.
- While the phone rings or is in a call, no call is placed: "The phone is busy" is shown and spoken for 3 seconds. An emergency number still opens the dialler. Android 8 and 9 tell which numbers these are only through a deprecated method, so there every number of up to three digits opens it, also outside a call.
- With TalkBack on, the countdown lasts at least 10 seconds, or as long as `getRecommendedTimeoutMillis` advises (API 29+).
- Without `CALL_PHONE`, or for an emergency number, open the dialler with the number filled in (`ACTION_DIAL`). The app then says "Press the green button". When there is nothing to call with, "Cannot call" is shown and spoken for 3 seconds.

### Speech

- Phrases put the name after a colon ("Calling: Anya", «Звоню: Аня»; "Opening: Radio", «Открываю: Радио»), because Russian names would otherwise need the right grammatical case.
- Speech never delays or blocks an action. With no engine or no voice for the language, the app is silent.
- Only a voice stored on the phone is used, so that no name is sent to a server.
- A broken speech engine costs the phrase, never the home screen or a call. An engine that crashed before the end of a phrase, or did not start within 10 seconds, is left alone for 3 minutes, because a second crash within two minutes brings up a dialog of Android that covers the home screen. After a second failure in a row it is left alone for a day. The checklist asks it even then, because the helper may just have repaired it, and a voice that it finds ends the rest. So does the choice of another engine, whose crashes are counted anew. Android 8 shows the dialog at the first crash; there the app closes it, and the countdown goes on. That takes a broadcast whose constant is deprecated, so it is written as text; the owner has approved this one way round the check.
- Known limits: an engine that crashes at its very start can still bring up the dialog on every version, because Android starts it again by itself. On Android 8 the dialog of an engine that crashes in native code at its very start is not recognised and cancels a call, at most once per rest; and the dialog stays when another app is already in front, until the Home button is pressed.
- Any voice of the language that is on the phone will do: British English where the American voice is only offered for download.
- On the home screen the volume keys change how loud the app speaks, never the ringer.
- With TalkBack on, the app's own speech is off so that phrases are not spoken twice.

### Settings

- The tile "Settings" opens the menu at once. The owner prefers the short way to the gate; a user who gets there by accident finds "Back" or wakes the phone up on the home screen.
- Holding the clock works also without that tile. It opens the gate: a huge "Home" button, three different digits and a large keypad. It looks like the home screen, because a finger that rests on the clock gets there by accident. The first wrong digit leads home.
- Behind it are ordinary Material 3 pages that follow the phone's font size and dark mode: a menu (the tiles with a tab for each screen, theme, speech, "Finish setup" and in its place later the checklist, the choice of the default launcher, all apps, Android settings, the reset of the tiles), a page per tile (person, app, all apps, regular phone, flashlight, settings, label, clear) and the list of apps.
- "Finish setup" leads to the checklist, because the setup is not finished while the phone still opens another home screen. Each point has a box that is ticked once the phone has it, and is looked at again whenever the helper comes back:
  1. The permissions. When the phone gets no answer or no longer asks, its page of the app opens with a hint.
  2. The SIM card for calls, only while Android would ask for one at every call: there are two or more, and none is chosen.
  3. A voice, unless speech is off. It leads to the voices that the chosen speech engine offers. Without an engine that works and knows the language it says that one has to be installed, and leads to the choice of an engine. While a voice is missing, the page looks for it every 5 seconds, because it may be downloaded in the background.
  4. The default launcher, the last one, because newer versions of Android open the home screen as soon as it is chosen.
- On Android 8 the choice of the default launcher opens the page "Default apps", where the list is one tap further.
- The tab of a side screen says how the screen is opened. The names on the tabs stay whole with the largest system font.
- Back from a tile leads to the menu. The menu always comes back with the tab that was open, or of the tile. Until setup is finished, the menu explains how to come back, and the checklist always does: nothing on the home screen reveals the hold.
- Every choice is saved at once, one after another. Only the label waits for its "Save" button.
- A person is picked in the phone's own contact list, which needs no permission. `READ_CONTACTS`, for the photo, `READ_CALL_LOG`, `CALL_PHONE` and `READ_PHONE_STATE` are asked for first, and the list opens whatever the answers.
- Opening an app from the list closes the settings, so Back from it leads home.
- Settings close when the phone falls asleep, also under the contact list or Android settings, and the phone wakes up on the home screen. Android settings may stay on top, one Back away from it: always on Android 8, and on newer versions while Grand Tap is not the default launcher.

## Data and Interfaces

```kotlin
sealed interface Tile {
    data object Empty : Tile
    data class Person(val label: String, val phoneNumber: String, val photoFile: String?) : Tile
    data class App(val label: String, val packageName: String, val activityName: String) : Tile
    data class AllApps(val label: String) : Tile
    data class StockLauncher(val label: String) : Tile
    data class Flashlight(val label: String) : Tile
    data class Settings(val label: String) : Tile
}

data class LauncherConfig(
    val tiles: List<Tile>,            // of the main screen, always 6
    val leftTiles: List<Tile>,        // always 8
    val rightTiles: List<Tile>,       // always 8
    val theme: ThemeChoice,           // BLACK, WHITE
    val speechEnabled: Boolean,
    val setupDone: Boolean,
    val closedCalls: Set<Long>,       // when the closed missed calls came, epoch millis
)
```

- Each field arrives with the step that first uses it. Unknown fields are ignored and missing ones take their defaults, so an update that adds or drops a field keeps the settings. The side screens are fields of their own for this reason: one long list would make the file of version 0.1.0 invalid. A side screen that was saved with six tiles gets two empty ones before them.
- Stored in a typed DataStore as JSON (`kotlinx.serialization`). A corrupted or unreadable file falls back to defaults instead of crashing.
- A person tile is a snapshot: name and number are saved and the photo is copied, so deleting or syncing contacts cannot break it.
- Missed calls are read anew from the call log every time. Only the times of those that the user has closed are stored, for 24 hours. A reading that fails is tried again at the next minute. Android knows when the app was installed: an update keeps that date, and a new phone starts afresh.
- Nothing goes to a cloud backup. A direct transfer to a new phone takes the settings along on Android 9 and later; Android 8 cannot tell the two apart, so there the phone is set up again.

### Permissions

| Permission | Why | If denied |
|---|---|---|
| `CALL_PHONE` | Call in one tap | The dialler opens with the number |
| `READ_PHONE_STATE` | No second call while the phone rings or is in a call. The phone asks for it together with `CALL_PHONE` | The dialler opens with the number |
| `READ_CONTACTS` | Photo, name of a missed caller | Silhouette; no missed calls |
| `READ_CALL_LOG` | Missed calls | No missed calls |
| `VIBRATE` | Tap feedback | Granted automatically |
| `SET_ALARM` | Open the alarms: many a clock app lets in only those who may also set one | Granted automatically |

`<queries>` declares launchable apps and the speech engine, so `QUERY_ALL_PACKAGES` is not needed.

### Palettes

Tile order is left to right, top to bottom, on the main screen. Row by row, the left screen has the colours 6 4, 2 3, 4 5, 6 1 and the right one 2 1, 3 4, 5 6, 1 2. Text on every tile must have a contrast of at least 7:1.

| Theme | Background | Text on tiles | Tiles |
|---|---|---|---|
| Black | `#000000` | `#000000` | `#FFD60A` `#5CD6FF` `#6EE77A` `#FFFFFF` `#FF9F45` `#FF9AD0` |
| White | `#FFFFFF` | `#FFFFFF` | `#0B3D91` `#8A1020` `#0B5A2A` `#5B1A8B` `#1C1C1C` `#7A3300` |

## Implementation Steps

Each step is one pull request. They are sequential.

1. **Project skeleton.** Repository, licence, `AGENTS.md` with the `CLAUDE.md` stub, Gradle wrapper and version catalog, empty home activity, the gates from [Quality Control](#quality-control).
   - Verify: CI is green, and the app can be chosen as the default launcher on an emulator.
2. **Home screen.** Config storage, both themes, clock, weekday, battery, the 2 × 3 grid.
   - Verify: nothing is clipped at 360 × 640 dp and at 412 × 915 dp, with the longest texts in both languages and the system font at maximum.
3. **Settings.** Hold-and-digits entry, tile page with person and app pickers, theme switch, all apps list.
   - Verify: a configured tile survives a restart; a short press on the clock never opens settings.
4. **Actions.** App launch, call countdown, vibration, speech with its switch in settings, spoken time.
   - Verify: cancel works; locking the phone mid-countdown places no call; everything works with speech off and with no speech engine.
5. **Missed calls.** Call log reader and the header row.
   - Verify: a missed call from a contact appears, one from an unknown number does not, and calling back clears it.
6. **Setup and hardening.** Setup checklist, removed apps, denied permissions, reboot, TalkBack pass.
   - Verify: a fresh install on the real phone can be set up without a computer, then runs for a week without intervention.
7. **Side screens.** Eight more tiles on the left and on the right.
   - Verify: a trembling tap never turns the screen; every way back leads to the main screen; the settings of version 0.1.0 are kept.
8. **Regular phone and all apps.** A tile for the home screen that came with the phone, and one for the list of every app.
   - Verify: Home, Back, a call, a sleep and a crash with Grand Tap as the default launcher, on Android 8 and 17, and with the launcher of the real phone.
9. **First tiles.** A layout for a new phone and the way back to it, the flashlight, the settings as a tile.
   - Verify: a fresh install shows tiles that work; a phone that was set up keeps its own; the light on the real phone.
10. **First release.** Signing key, release workflow, signed APK on GitHub Releases, as described in [Releases](#releases). The release page says how to open the settings. Tagging and publishing are done only at the owner's request.
   - Verify: the APK downloaded from GitHub installs over the previous version and keeps its settings.
11. **Next alarm.** The next alarm in the header and in what the clock says, and the way to the clock app.
    - Verify: an alarm that is set, moved or removed in the clock app of the real phone shows in the header; a missed call hides neither the alarm nor the battery.

If a tile's app has been removed, tapping it shows and speaks "App not found" full screen for 3 seconds. An app whose start screen was renamed by an update still opens and keeps an icon. The pictures are loaded again at every return to the home screen, so an app that was installed again gets its icon back.

## Quality Control

Set up in step 1, taken from the owner's SpendControl project. There are no baselines: the code starts clean and stays clean.

| Gate | Tool | Fails on |
|---|---|---|
| Formatting | Spotless with ktlint | Any deviation; also in the pre-commit hook |
| Code smells | detekt with type resolution | Any finding, including `!!` |
| Compiler | Kotlin | Any warning |
| Android rules | Android Lint | Any warning |
| Coverage | Kover | Less than 80% of lines in logic that needs no Android; the rest is left to the device tests |
| Device tests | Emulators on API 26 and 36 | Any failure, or a run without a single test |
| Secrets | gitleaks over the whole history | Any secret, including signing passwords |
| Security | semgrep | Any finding |

`./gradlew check` runs everything that needs no device or network. CI runs all gates on every pull request. Renovate updates the dependencies.

## Releases

- A release is started by hand: the workflow `Release` on `main`. It runs all checks on that commit, builds the signed `grand-tap.apk`, and only then creates the tag and the GitHub Release.
- The tag is `v<versionName>+<versionCode>`. The version code is the number of commits, so every release installs over the one before, and none needs a commit that only raises a number.
- A release begins as a pre-release. Once it has been tried on another phone than the user's, "Set as a pre-release" is unticked and "Set as the latest release" ticked by hand, because a broken build would leave the user without a home screen. `https://github.com/pravbeseda/grand-tap/releases/latest/download/grand-tap.apk` always leads to the latest version that passed this. A version older than that one is never made the latest again, because phones that have the newer one would refuse it.
- The key never changes: a phone refuses an update that is signed with another one, and removing the app removes its settings. The key and its password are outside the repository, and as `ANDROID_KEYSTORE_B64` and `GT_STORE_PASSWORD` in the GitHub environment `release`, which only `main` can read. The workflow compares the certificate with the known one before it publishes. A local `./gradlew assembleRelease` signs when the Gradle properties `GT_STORE_FILE` and `GT_STORE_PASSWORD` are set.
- Google Play makes a key of its own unless it is given one. For the same signature in both places, choose "Change app signing key" there before the first release to open testing or production, and hand over this key.
- A debug build has another signature, so a phone that has one needs it removed once before the first release.

## Files to Create

Paths under `app/src/main/kotlin/dev/kalugaman/grandtap/` unless they start with `/`.

| File | Purpose |
|---|---|
| `/settings.gradle.kts`, `/build.gradle.kts`, `/gradle/libs.versions.toml`, `/app/build.gradle.kts` | Build |
| `/.github/workflows/ci.yml`, `/.github/workflows/release.yml`, `/.github/release-notes.md` | Checks (step 1), release (step 10), the fixed part of the release page |
| `/config/detekt/detekt.yml`, `/.editorconfig`, `/.gitleaks.toml`, `/renovate.json5`, `/.githooks/` | Quality control |
| `/LICENSE`, `/AGENTS.md`, `/CLAUDE.md`, `/.gitignore` | Repository |
| `/app/src/main/AndroidManifest.xml` | Home activity, settings activity, permissions, queries |
| `/app/src/main/res/values/strings.xml`, `values-ru/strings.xml` | Texts |
| `GrandTapApp.kt` | Creates the shared objects and passes them on explicitly |
| `config/LauncherConfig.kt`, `config/ConfigStore.kt` | Models and storage |
| `home/HomeActivity.kt`, `home/HomeScreen.kt`, `home/Header.kt`, `home/TileGrid.kt`, `home/TileView.kt` | Home screen; the menu shows the same grid |
| `home/HeaderState.kt`, `home/Charger.kt`, `home/CallTime.kt`, `home/AlarmTime.kt`, `home/TapFilter.kt` | Pure logic: what the header shows, when the charger was connected or taken off, when a missed call came, when the next alarm rings, which taps count |
| `home/Hold.kt` | The tap on the header and the 5 second hold on the clock |
| `home/HomePage.kt`, `home/Swipe.kt`, `home/Slide.kt` | The three screens, which one is open and which movement leads where; the finger; the screens that move with it |
| `home/DeviceStatus.kt`, `home/TileImages.kt`, `home/InstalledApps.kt` | Clock, alarm and battery updates; photos and app icons; listing and opening apps |
| `home/Cover.kt`, `home/CoverScreen.kt`, `home/QuestionScreen.kt` | The call countdown, the notices and the questions about a missed call and the regular phone: logic, screens |
| `home/AllAppsScreen.kt`, `home/AppIcon.kt` | The list of all apps; the icon in a list |
| `home/DefaultLayout.kt`, `home/Flashlight.kt` | The tiles of a new phone and the symbols of their apps; the light |
| `home/StockLauncher.kt` | Where the Home button leads while the regular phone is open, and when that ends |
| `home/Buzz.kt` | Vibration |
| `call/Caller.kt` | Length of the countdown, placing the call |
| `call/MissedCalls.kt` | Reads the call log; a pure function picks the call to show |
| `speech/Speaker.kt`, `speech/SpeechFailures.kt`, `speech/EngineWatch.kt` | Wrapper around `TextToSpeech`; keep a broken engine from ending the app and from cancelling a call |
| `settings/SettingsActivity.kt`, `settings/Page.kt`, `settings/SettingsPage.kt` | The settings activity, where Back leads, the common frame |
| `settings/SettingsGate.kt`, `settings/GatePage.kt` | The digits: logic and page |
| `settings/MenuPage.kt`, `settings/TilePage.kt`, `settings/LabelDialog.kt`, `settings/AppList.kt`, `settings/SetupChecklist.kt` | Helper's pages |
| `settings/PhoneState.kt` | Permissions, SIM card and default launcher, and the pages of Android to which the menu and the checklist lead |
| `settings/SettingsEditor.kt`, `settings/PickedContacts.kt`, `settings/PhotoFiles.kt` | Saving changes in order; a contact as a tile; photo copies |
| `ui/Palette.kt`, `ui/BigText.kt`, `ui/ReadOnReturn.kt` | Colours of both themes; text that fills its space; what may have changed while another screen was in front |

## Testing Plan

Test-first everywhere: a failing test comes before the code, on a device where the behaviour needs Android.

- **Unit:** header state for every mix of battery and missed call; the next alarm today, tomorrow, within a week and later; the charger connected, taken off and with a loose plug; the digits, repeated taps, changes saved in order, photo clean-up; missed-call selection (unknown number, called back, answered later, closed, older than 24 hours, before installation); countdown (its length, one call, cancel, a late timer, the quiet second after it); config round trip, a file without side screens, one with six tiles on them and a corrupted one; the first tiles, given only to a new phone, and what stands in for a missing app; which movement is a swipe and where it leads; how the screens move with the finger and after it; how long the regular phone stays open; contrast of at least 7:1 for every palette pair, and no place with the same colour on two screens.
- **Compose UI:** six tiles render; the apps of a new phone show their symbols in the colour of the label, and no other app does; double tap acts once; taps, slips and swipes at every speed; the screen goes with the finger, turns before it lifts, and goes back after a weak swipe; every way back from a side screen, from the list of all apps and from the regular phone; a touch, Back, leaving, locking, a window on top and a new activity each prevent the call, a crash of the speech engine does not; settings open only by their tile, or after the hold and the correct digits; the tiles are reset only after the question.
- **Emulators:** API 26 and 36 in CI; API 26, 36 and 37 locally through `with-emulator`.
- **By hand on the real phone:** a real call, a missed call, speech, reboot, TalkBack, dual SIM, and the alarms of its clock app, swipes by the user: 40 dp and a sixth of the width are guesses. A third of the width was too much.

## Risks

- **Developer verification.** Google plans to extend it to all apps on certified Android devices in 2027, with no exact date published. After that, an APK from an unregistered developer installs only over ADB or through an "advanced flow" with a one-day wait. A public release beyond 50 devices needs a full account: a $25 fee and a government ID. A Play Console account can also register apps that are distributed outside Google Play. Decide before the first release. Source: https://developer.android.com/developer-verification
- **Call log access for APKs installed outside a store** works on an Android 17 emulator, with the APK opened from the Files app: the usual question appears. It also works on a Samsung phone with Android 17, installed over ADB. Another phone maker or installer may still refuse it. Without access the header simply shows no missed calls.
- **Google Play** restricts call log access to default phone and assistant apps, so a Play version would have to drop missed calls or come after the dialler below.
- **The notification shade** can still be pulled down. Blocking it needs kiosk mode, which was rejected as too hard to install.

## Not in v1

1. Own large dialler and incoming call screen. Next stage: until then, incoming calls use the phone's standard screen with small buttons.
2. Large SMS screen.
3. Calls through messengers.
4. Tablets and landscape.
5. Publishing on F-Droid and Google Play.
