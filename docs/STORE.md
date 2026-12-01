# Publishing SmokeLog to Google Play and the App Store

The code side is ready: release builds, signing setup, the privacy files each store requires, AI consent, and a privacy policy ([PRIVACY.md](PRIVACY.md)). What's left needs your developer accounts and decisions, listed below.

## Before you start: the Traeger risk

SmokeLog reads grill temperatures through Traeger's cloud service, which has no public API. It uses the same service the Traeger app does, with the user's own login. Both stores can reject or later remove an app that uses another company's service without permission:

- **Apple** guideline 5.2.2: an app that uses a third-party service must be specifically permitted to by that service's terms.
- **Google Play** has a similar intellectual-property and API-use policy.

Options:

1. **Submit as is.** The app clearly says it isn't affiliated with Traeger, and everything else works without a grill (manual readings, the demo grill). It may pass review, or be asked to remove the Traeger feature.
2. **Ask Traeger for permission first**, and mention it in the review notes.
3. **Ship without Traeger recording** in the store builds, and keep it in the GitHub builds.

The same applies, more mildly, to the "Traeger" name in your listing. Say "works with Traeger WiFIRE grills" rather than using it in the app name or icon.

---

## Google Play

### 1. Account (one-time)

- Create a developer account at <https://play.google.com/console> ($25 one-time, identity verification).
- **New personal accounts must run a closed test with at least 12 testers for 14 days** before production access is granted. Plan for this.

### 2. Upload key (one-time)

Create the key that signs your uploads. Google then re-signs the app for users with "Play App Signing". Run this yourself; it asks you to choose passwords:

```bash
keytool -genkeypair -v -keystore ~/smokelog-upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
```

Then create `keystore.properties` in the project root (it's git-ignored):

```properties
storeFile=/Users/you/smokelog-upload.jks
storePassword=…
keyAlias=upload
keyPassword=…
```

Back up the `.jks` file and passwords somewhere safe. Losing them means asking Google to reset the upload key.

### 3. Build the bundle

```bash
./gradlew bundleRelease
```

Upload `app/build/outputs/bundle/release/app-release.aab`. Without `keystore.properties` the bundle is signed with the debug key, which Play rejects.

Each upload needs a higher `versionCode` in `app/build.gradle.kts`.

### 4. App content forms in Play Console

| Form | Answer |
|---|---|
| Privacy policy | `https://github.com/handzelrm/smokelog/blob/main/docs/PRIVACY.md` (or a GitHub Pages copy) |
| Ads | No ads |
| App access | All features available without special access. Note for reviewers: tap **Record from grill → Demo grill (simulated)** to try recording without a Traeger. AI needs the Claude app or an API key. |
| Content rating | Questionnaire: utility/reference app; no violence, gambling, user-to-user communication. Expect "Everyone". |
| Target audience | 18+ (or 13+). Not for children. |
| Data safety | See below |
| Foreground service | Type **Connected device**. Use: "Records live temperatures from the user's Wi-Fi grill and its meat probes for the length of a cook (often 12–18 hours) while the screen is off." Google asks for a short video of this; record the demo grill with the notification showing. |
| Government / financial / health | None |

**Data safety answers:**

- Does the app collect or share user data? **Yes.**
- Encrypted in transit? **Yes.**
- Way to request deletion? **No accounts.** Data is deleted in the app or by uninstalling.
- Data types:
  - **Personal info → Email address.** Collected, not shared. Purpose: App functionality. Optional (Traeger login).
  - **App activity → Other user-generated content** (cook notes and details for AI). Collected, shared with Anthropic. Purpose: App functionality. Optional, user-initiated.
  - Photos, location, contacts, identifiers: **not collected**.

### 5. Store listing

- App icon: [store/play-icon-512.png](store/play-icon-512.png) (512×512, ready).
- Feature graphic: 1024×500, needs to be made.
- Phone screenshots: at least 2. Existing ones are in [screenshots/](screenshots/).
- Short description (≤80 chars), e.g. "Log smoked-meat cooks, plot live grill temps, and learn from every brisket."
- Category: Food & Drink.

---

## Apple App Store

### 1. Account (one-time)

- Join the Apple Developer Program at <https://developer.apple.com/programs/> ($99/year).
- In App Store Connect, create the app with bundle ID **com.smokelog.ios**. Register it under Certificates, Identifiers & Profiles first if Xcode doesn't do it for you.

### 2. Signing

Set your team ID in `ios/project.yml` (`DEVELOPMENT_TEAM: "XXXXXXXXXX"`), then regenerate the project:

```bash
cd ios && xcodegen generate
```

Signing is automatic. Xcode creates the certificates when you're signed in under Xcode → Settings → Accounts.

### 3. Build and upload

In Xcode: choose **Any iOS Device**, then **Product → Archive → Distribute App → App Store Connect**. Each upload needs a higher `CURRENT_PROJECT_VERSION` in `ios/project.yml`. Use TestFlight to try it on your iPhone before submitting.

### 4. App Store Connect answers

| Item | Answer |
|---|---|
| Privacy policy URL | Same as Google Play |
| App Privacy | **Email Address**: App Functionality, linked to user, no tracking. **Other User Content**: App Functionality, not linked, no tracking. Matches `PrivacyInfo.xcprivacy`. |
| Encryption | Already answered in the app (`ITSAppUsesNonExemptEncryption = NO`; it only uses HTTPS). |
| Age rating | Questionnaire: all "None". Expect 4+. |
| Category | Food & Drink |
| Sign-in for review | Not required. Review notes: "No account needed. To try recording, open a cook, tap Record from grill, then Demo grill (simulated). AI features use the Claude app or the user's own Anthropic API key. SmokeLog is not affiliated with Traeger; Traeger recording uses the user's own Traeger login." |
| Screenshots | 6.9" iPhone (1320×2868 or 1290×2796) required. Take them in the iPhone simulator with Cmd-S. |

### iPhone-specific notes

- iOS doesn't allow long background network connections, so the app keeps the screen awake while recording. Say so in the description ("keep SmokeLog open on a charger during a cook") so reviewers don't treat it as a bug.
- The app is iPhone-only (no iPad build), so iPad screenshots aren't needed.

---

## What the app already does for the stores

- **Android:**
  - Targets Android 16 (API 36), the level Play requires for new apps and updates.
  - Builds a minified, signed release bundle.
  - Native libraries pass the 16 KB page-size check.
  - Logins are excluded from backups, and the app recovers if its encrypted settings can't be read.
- **iPhone:**
  - Privacy manifest (`PrivacyInfo.xcprivacy`).
  - Encryption export flag.
  - Version numbers come from `project.yml`.
  - Camera usage text.
  - App category.
- **Both:**
  - Asks for permission before the first AI request.
  - Permission can be withdrawn in Settings → Privacy.
  - Privacy policy link and a "not affiliated with Traeger or Anthropic" note in Settings.
