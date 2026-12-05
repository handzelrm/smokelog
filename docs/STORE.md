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

Then create `smokelog-keystore.properties` in your home folder (next to the key), or `keystore.properties` in the project root (it's git-ignored):

```properties
storeFile=/Users/you/smokelog-upload.jks
storePassword=…
keyAlias=upload
keyPassword=…
```

Back up the `.jks` file and passwords somewhere safe. Losing them means asking Google to reset the upload key.

### 3. Build the bundle

```bash
./gradlew bundlePlayRelease
```

Upload `app/build/outputs/bundle/playRelease/app-play-release.aab`. Use the **play** build, not the github one: the github build links to Buy Me a Coffee, which Play doesn't allow. Without `keystore.properties` the bundle is signed with the debug key, which Play rejects.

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
| In-app purchases | Yes: optional tips (see "Tip jar" below) |

**Data safety answers:**

- Does the app collect or share user data? **Yes.**
- Encrypted in transit? **Yes.**
- Way to request deletion? **No accounts.** Data is deleted in the app or by uninstalling.
- Data types:
  - **Personal info → Email address.** Collected, not shared. Purpose: App functionality. Optional (Traeger login).
  - **App activity → Other user-generated content** (cook notes and details for AI). Collected, shared with Anthropic. Purpose: App functionality. Optional, user-initiated.
  - Photos, location, contacts, identifiers: **not collected**.

### 5. Tip jar products

Create these under **Monetize → Products → In-app products** (one-time products). The app sorts them by price and shows each one's localized price:

| Product ID | Name | Price |
|---|---|---|
| `tip_1` | Small tip | $1.00 |
| `tip_3` | Coffee tip | $3.00 |
| `tip_5` | Rub tip | $5.00 |
| `tip_10` | Brisket tip | $10.00 |

The app consumes each tip once it's paid, so the same tip can be given again. A custom amount isn't possible through Play Billing; it's only on the Buy Me a Coffee page in the GitHub build.

To test, add your Google account as a **license tester** (Settings → License testing) and install the app from an internal test track. Test purchases aren't charged. Tips can't be tested before the app is on a Play test track.

Payments go through Google, so they don't change the Data safety answers above. SmokeLog never sees payment details.

Google keeps 15% of tips (the rate for your first $1M a year, after you enroll in the 15% service-fee tier).

### 6. Store listing

Everything is in [store/listing.md](store/listing.md): app name, short and full description, category, and the graphics (icon, 1024×500 feature graphic, four 1080×1920 phone screenshots).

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

### 4. Tip jar products

Under your app, open **Monetization → In-App Purchases** and create four **Consumable** purchases:

| Product ID | Reference name | Display name | Price |
|---|---|---|---|
| `tip_1` | Tip $1 | Small tip | $1.00 |
| `tip_3` | Tip $3 | Coffee tip | $3.00 |
| `tip_5` | Tip $5 | Rub tip | $5.00 |
| `tip_10` | Tip $10 | Brisket tip | $10.00 |

Each one needs a short description (e.g. "A one-time tip for SmokeLog's developer. It doesn't unlock anything.") and a review screenshot of the **Support SmokeLog** section in Settings. Select them on the version page under **In-App Purchases** when you submit the first time, or App Review won't see them.

Before your products are set up, run the app from Xcode (Cmd-R) to try the tip jar. The scheme uses `ios/StoreKit/Tips.storekit`, a local test store with the same four tips. The unit tests in `TipJarTests` use it too.

Apple keeps 15% under the App Store Small Business Program (enroll in it; otherwise 30%). A custom amount isn't possible through In-App Purchase.

You'll also need to accept the **Paid Applications** agreement and add banking and tax details under **Business** before tips can be sold.

### 5. App Store Connect answers

| Item | Answer |
|---|---|
| Privacy policy URL | Same as Google Play |
| App Privacy | **Email Address**: App Functionality, linked to user, no tracking. **Other User Content**: App Functionality, not linked, no tracking. Matches `PrivacyInfo.xcprivacy`. |
| Encryption | Already answered in the app (`ITSAppUsesNonExemptEncryption = NO`; it only uses HTTPS). |
| Age rating | Questionnaire: all "None". Expect 4+. |
| Category | Food & Drink |
| Sign-in for review | Not required. Review notes: "No account needed. Settings → Support SmokeLog has optional tips (consumable in-app purchases) that don't unlock anything. To try recording, open a cook, tap Record from grill, then Demo grill (simulated). AI features use the Claude app or the user's own Anthropic API key. SmokeLog is not affiliated with Traeger; Traeger recording uses the user's own Traeger login." |
| Screenshots | 6.9" iPhone, 1320×2868: `store/appstore-screenshot-1.png` … `4.png`. |

### 6. Store listing

Name, subtitle, promotional text, keywords, description, URLs and screenshots are in [store/app-store.md](store/app-store.md).

### iPhone-specific notes

- iOS doesn't allow long background network connections, so the app keeps the screen awake while recording. Say so in the description ("keep SmokeLog open on a charger during a cook") so reviewers don't treat it as a bug.
- The app is iPhone-only (no iPad build), so iPad screenshots aren't needed.

---

## What the app already does for the stores

- **Android:**
  - Targets Android 16 (API 36), the level Play requires for new apps and updates.
  - Builds a minified, signed release bundle (`play` flavor), with tips through Play Billing 8.
  - Native libraries pass the 16 KB page-size check.
  - Logins are excluded from backups, and the app recovers if its encrypted settings can't be read.
- **iPhone:**
  - Privacy manifest (`PrivacyInfo.xcprivacy`).
  - Encryption export flag.
  - Version numbers come from `project.yml`.
  - Camera usage text.
  - App category.
  - Tip jar through StoreKit 2, with a local StoreKit test file.
- **Both:**
  - Asks for permission before the first AI request.
  - Permission can be withdrawn in Settings → Privacy.
  - Privacy policy link and a "not affiliated with Traeger or Anthropic" note in Settings.
