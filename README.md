# SmokeLog

An app for logging smoked-meat cooks, for Android and iPhone (see [`ios/`](ios/README.md) for the iPhone version). It records how each cook was prepared and run, plots live Traeger temperatures, lets you share a cook, and uses Claude to fill the log from notes and to review your cooks.

## Screenshots

| | Cook page with live temperature chart | Setup & prep / meat picker | New cook with notes from last time |
|---|---|---|---|
| **iPhone** | <img src="docs/screenshots/ios-cook.png" width="240" alt="iPhone cook page: milestones and a 12-hour brisket temperature chart with stall, wrap and off markers"> | <img src="docs/screenshots/ios-setup.png" width="240" alt="iPhone setup and prep details: smoker, placement, fat cap, water pan, trim, seasoning, brine, injection"> | <img src="docs/screenshots/ios-new-cook.png" width="240" alt="iPhone new cook form showing notes from the last brisket cook"> |
| **Android** | <img src="docs/screenshots/android-cook.png" width="240" alt="Android cook page: temperature chart with touch tooltip showing pit and probe values"> | <img src="docs/screenshots/android-meat-picker.png" width="240" alt="Android meat dropdown grouped by category"> | <img src="docs/screenshots/android-new-cook.png" width="240" alt="Android new cook form showing notes from the last brisket cook"> |

*Sample data: a 14.5 lb brisket smoked at 250°F, with a stall around 155–165°F, wrapped in butcher paper, pulled at 203°F and rested in a cooler.*

## Install on your phone

**iPhone:** build and install with Xcode, see [ios/README.md](ios/README.md).

**Android** (8.0 or newer):

1. On your Android phone, open this repo's [**Releases**](../../releases/latest) page and download `SmokeLog.apk`.
2. Open the downloaded file. If Android asks, allow your browser (or Files app) to **install unknown apps**, then tap **Install**.
3. Open **SmokeLog** and allow notifications. They show recording status during a cook and alert you when a probe reaches its target.
4. Optional setup in **Settings** (gear icon):
   - **Traeger account:** enter your Traeger app email and password, then tap **Test connection**. Your grills should be listed.
   - **AI assistant:** keep **Claude app on this phone** (install [Claude](https://play.google.com/store/apps/details?id=com.anthropic.claude) from the Play Store), or switch to **API key** and enter an Anthropic API key.

> Google Play Protect may warn that the app is from an unknown developer, because it isn't on the Play Store. The APK is a debug build signed with a development key. To update, install the newer APK over the old one; your cooks are kept.

### Install from a computer (USB)

With [USB debugging](https://developer.android.com/studio/debug/dev-options) turned on and the phone plugged in:

```bash
adb install -r SmokeLog.apk
```

## What it tracks

| Area | Fields |
|---|---|
| Meat | meat chosen from a grouped list of common smoked meats (beef, pork, poultry, lamb & game, seafood, other) or typed in; cut/style from that meat's list or typed in; weight |
| Prep | trim, binder, seasoning (and how long before), dry brine and duration, wet brine and duration, injection (and how long before), notes |
| Smoker | smoker model, pellets/wood, target temp, placement (rack/zone and notes), fat cap up/down, water pan yes/no and notes |
| Cook | meat-on time and starting internal temp |
| Wrap | method (butcher paper, foil, foil boat, …), time, internal temp, elapsed time at wrap, notes (tallow, butter…) |
| Off & rest | time taken off, internal temp, total cook time (and h/lb), rest location (cooler, oven, …), rest end time or length, notes |
| Timeline | spritzes, temp changes, flips, stalls, custom notes |
| Result | 1–5 rating and notes |
| Photos | take pictures with the camera or add up to 10 from the photo library; captions; full-screen viewer (swipe between photos); included when sharing |
| Notes for next cook | free text; shown at the top of your next cook of the same meat (up to the 3 most recent) |

On the cook screen, the **Wrapped now**, **Taken off now** and **Rest done now** buttons record the current time and the current probe temp. While recording from the grill, **Taken off now** doesn't stop the recording: the probes keep logging so you can watch carryover and the rest (the pit line stops there), and **Rest done now** ends the recording.

## Organizing and search

- **Categories:** every cook is filed under Beef, Pork, Poultry, Lamb & game, Seafood or Other, worked out from the meat (including meats you type yourself). Change it under **Organize** when editing a cook.
- **Tags:** add your own labels, such as *Competition* or *Thanksgiving*. They travel with shared cooks.
- **Filter:** tap category and tag chips above the list. Several categories show cooks in any of them; several tags show cooks that have all of them.
- **Sort and group:** newest, oldest, highest rated, longest or by name; grouped by category, meat or month. Your choice is remembered.
- **Search:** looks through titles, meats, tags, seasoning, brines, wood, notes, timeline events, photo captions and AI debriefs, ignoring accents and capitals. Every word has to match, and each result shows where it matched.
- **Swipe between cooks:** open a cook, then swipe left or right to go to the next or previous cook in the list as it was filtered, searched and sorted. The title shows where you are ("3 of 8").

## Comparing cooks

On a cook's screen, **Compare** (shown once you have two cooks of the same meat) puts cooks of the same meat and cut side by side. Turn on **Include every … cut** to compare across cuts. Pick up to 5 cooks; the latest ones are picked at first.

- **Chart:** each cook's main-probe temperature over the first 36 hours, on one chart with a color per cook.
- **Table:** date, weight, pit temp, smoker, wood, seasoning, total time, hours per lb, stall length, wrap, pull temp, rest, rating and notes. Rows no cook has are hidden.
- **Stall** is the longest stretch the probe stayed within 8°F while between 140°F and 185°F (30 minutes or more).
- **AI comparison:** Claude explains what changed between the cooks and what to try next time (see below).

## Traeger integration

- In **Settings**, enter your Traeger app (WiFIRE) email and password, then tap **Test connection**.
- On a cook, tap **Record from grill** and pick a grill. A foreground service subscribes to the grill's live MQTT feed and saves pit, set and probe temps every 60 s (you can change the interval). It keeps running when the phone is locked. If the grill goes quiet, the app asks it for an update every minute, and the line under the live numbers says what the connection is doing.
- **Up to four probes at once:** two wired (**Probe**, **Probe 2**) and two Bluetooth (**Bluetooth 1**, **Bluetooth 2**). Each probe has its own live tile and chart line, and its own notification when it reaches the target set on the grill.
- The chart shows pit, each probe, pit-set and probe-target lines on one °F axis, with markers for the wrap and off times. Touch and drag on the chart to see the values at any point.
- **Demo grill (simulated)** runs a simulated brisket cook (one simulated minute per second), so you can try the chart without a grill.
- Without a Traeger, use **Add reading…** to enter temperatures by hand.

### Finish-time forecast

While a cook is going, each probe with a goal shows how long it has left and when it should be done, for example "Probe: about 1h 40m to 203°F · done around 3:21 PM". The chart continues the probe's line as a dashed projection to the goal, and on Android the recording notification shows the finish time.

- **Goal:** the target set for that probe on the grill. Without one, the first probe uses the usual pull temp for the meat (203°F for brisket, 165°F for turkey…), marked "typical".
- **How it's worked out:** meat heats in proportion to how much hotter the pit is than the meat, so it slows as it nears the goal. The app takes the probe's rise over the last hour, divides by the average pit-minus-meat gap to get a heating rate for this piece of meat, and projects that curve against the pit's set temperature. Turning the grill up shortens the estimate right away.
- **Stall:** if the probe sits flat between 140°F and 185°F for 20 minutes, it reports the stall and how long it'll take once the temperature climbs again, instead of an estimate that runs for days.
- It needs 15 minutes of readings. With manual readings and no pit temperature, it projects the probe's recent rise in a straight line.

> **Caveat:** Traeger has no official public API. `traeger/TraegerClient.kt` uses the same AWS Cognito, REST and IoT MQTT endpoints as the Traeger app and the community Home Assistant integration. Traeger could change these at any time. If the live feed breaks, `TraegerClient.kt` and `MqttWebSocket.kt` are the files to update. The live feed and Bluetooth probes were tested on a Timberline XL; two wired probes at once are covered by tests but not yet confirmed on a grill.

## Sharing

- **Share summary (text)** sends a readable recap of the cook (setup, prep, wrap, timings, timeline, result) through any messaging or email app.
- **Share full cook file** sends a `.smokelog.json` file that includes every temperature reading. When another SmokeLog user opens the file, the cook is imported with its full chart.

## AI assistant (Claude)

Choose how SmokeLog talks to Claude in **Settings → AI assistant**:

- **Claude app on this phone** (default, no API key): SmokeLog opens the Claude app with your notes or cook data. In Claude, pick **New session**, send, then long-press the reply → **Copy**, return to SmokeLog and tap **Paste Claude's reply**. Uses your Claude subscription. (The Claude app can't send answers back to other apps automatically, hence the copy/paste step.)
- **API key**: fully automatic using an Anthropic API key (default model `claude-opus-5-5`), billed separately.

Features:

- **Quick fill with AI** (edit screen): type or dictate notes in your own words (*"14 lb prime packer, dry brined overnight, on at 6 at 250 fat down, wrapped in pink paper with tallow at 165 around 1"*). Claude fills in the matching fields and adds timeline events and readings. Review the result, then tap Save.
- **AI pitmaster** (cook screen): a debrief based on your temperature log (stall length, pit stability, hours per pound, wrap timing), compared with your past cooks of the same meat and your "notes for next cook". You can also ask your own questions. A pasted Claude-app reply is saved with the cook.
- **AI comparison** (compare screen): Claude compares the picked cooks (setup, timings, stall, temperature curves, ratings and notes) and suggests what to change next time. You can ask a specific question, such as *which wrap worked better?*

Data only leaves the phone when you tap an AI button. Credentials are kept in `EncryptedSharedPreferences`.

## Build from source

Open the folder in Android Studio (Ladybug or newer) and run the `app` configuration, or from a terminal with JDK 17 and the Android SDK (API 36):

```bash
./gradlew assembleGithubDebug
```

The APK is written to `app/build/outputs/apk/github/debug/app-github-debug.apk`; this is the `SmokeLog.apk` on the Releases page. Run the tests with `./gradlew testGithubDebugUnitTest`. Min SDK 26, target SDK 36.

There are two builds of the app (product flavors):

- **github** (the default): the APK on GitHub Releases. **Support SmokeLog** links to Buy Me a Coffee.
- **play**: the Google Play bundle. **Support SmokeLog** is a tip jar through Play Billing, because Play doesn't allow links to outside payments. Its code is in `app/src/play/`.

### Publishing to Google Play and the App Store

`./gradlew bundlePlayRelease` builds the Play bundle (signed with your upload key from `keystore.properties`). The iPhone app is archived from Xcode. [docs/STORE.md](docs/STORE.md) walks through both stores: accounts, signing, the privacy and data-safety answers, and review notes. The privacy policy is [docs/PRIVACY.md](docs/PRIVACY.md).

## Support SmokeLog

SmokeLog is free, with no ads. If it helped your cook, you can [buy me a coffee](https://buymeacoffee.com/handzelo) ☕. The app has the same link under **Settings → Support SmokeLog**. Store builds offer tips through Google Play or the App Store instead.

## Feature requests

Have an idea or found a bug? In the app, **Settings → Feedback** has **Report a problem** and **Suggest a feature**. They open a GitHub issue (you need a free GitHub account) filled in with the app version, OS and phone model. Or [open an issue](../../issues/new/choose) using the **Feature request** or **Bug report** template. Planned and requested features are tracked in [issues labelled `enhancement`](../../issues?q=is%3Aissue+label%3Aenhancement).

## Layout

```
app/src/main/java/com/smokelog/
  SmokeLogApp.kt            app container (DB, settings, Traeger, AI)
  data/                     Room entities + DAO, encrypted settings, formatting
  traeger/                  Traeger cloud client, MQTT live feed, foreground recorder service
  share/CookShare.kt        text summary, JSON export/import, share intents
  ai/AiAssistant.kt         Claude: notes → fields, cook analysis
  ui/                       Compose screens, temperature chart
```
