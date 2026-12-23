<div align="right">

[English](README.md) · [Español (España)](README.es-ES.md)

</div>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="branding/svg/vetoring-logo-mark-horizontal-negative.svg" />
    <source media="(prefers-color-scheme: light)" srcset="branding/svg/vetoring-logo-mark-horizontal-positive.svg" />
    <img src="branding/svg/vetoring-logo-mark-horizontal-negative.svg" alt="VetoRing" width="320" />
  </picture>
</p>

<div align="center">

### 100% offline Android call screening with independent rules per SIM card & eSIM

No internet access · Never reads your system call log · No ads · No subscriptions · Free & Open Source (GPL-3.0)

[Official Website](https://vetoring.app/) · [Privacy Policy](PRIVACY.md) · [Web Privacy Policy](https://vetoring.app/privacy) · [GPL-3.0 License](LICENSE) · [Translate on Weblate](https://hosted.weblate.org/projects/vetoring/)

</div>

---

## Key Features

- **100% Private & Offline by Design:** VetoRing does not declare `android.permission.INTERNET`, uses `android:allowBackup="false"`, and contains zero ads, trackers, accounts, or cloud sync.
- **Native Call Screening (`CallScreeningService`):** Evaluates incoming calls before your phone rings without replacing your default Phone app and without requesting `READ_CALL_LOG`.
- **Independent Multi-SIM & eSIM Profiles:** Configure one **Global** rule or separate rules and Blacklist/Whitelist containers per **SIM 1**, **SIM 2**, and dedicated **eSIM** profiles (`subscriptionId`).
- **Flexible Filtering & Veto Actions:**
  - Block hidden/private numbers, Blacklist numbers/patterns, all incoming calls, or unknown callers (allowing Contacts and/or Whitelist).
  - Choose between **Reject call** or **Silence call** (with optional quiet notification).
- **Double-Condition Repeat-Call Exception:** Allow urgent callers through if they call repeatedly (`#2` to `#10`) within a configurable `MM:SS` time window.
- **Multiple Schedules & Inverted Mode:** Filter only within chosen days and time windows — or invert the rule to *not* filter during those hours (including overnight windows).
- **Friendly Pattern Builder & Live Testers:** Match by **Exact number** (handles local vs international country prefix automatically), **Starts with**, **Ends with**, **Contains**, or **Wildcards (`*` and `?`)**, with a real-time **Live pattern tester** and an offline **Rule Simulator**.
- **Searchable Local History & JSON Backups:** Filter by SIM, outcome, or search query, add/remove numbers with one tap, configure auto-retention (`7 days` to `Unlimited`), and export/import local JSON backups via Storage Access Framework (SAF).
- **Material 3 Expressive UI:** Follows Light and Dark system themes automatically, featuring **VetoRing Coral** by default plus optional **Dynamic Color (Material You)** and per-app language selection.

---

## Screenshots

<table>
  <tr>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="190" alt="Rules Dark" /><br /><sub><b>Rules &amp; Multi-SIM</b></sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="190" alt="Repeat Call &amp; Schedules" /><br /><sub><b>Repeat Call &amp; Schedules</b></sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="190" alt="Pattern Live Tester" /><br /><sub><b>Pattern Builder &amp; Live Tester</b></sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="190" alt="Call History" /><br /><sub><b>Call History</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.png" width="190" alt="Whitelist &amp; Blacklist" /><br /><sub><b>Blacklist &amp; Whitelist</b></sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6.png" width="190" alt="Settings" /><br /><sub><b>Settings &amp; Appearance</b></sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/7.png" width="190" alt="Rule Simulator" /><br /><sub><b>Offline Rule Simulator</b></sub></td>
    <td align="center"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/8.png" width="190" alt="Onboarding" /><br /><sub><b>Guided Onboarding</b></sub></td>
  </tr>
</table>

---

## Minimal Permissions Model

Only the Android Call Screening role is required. All other permissions are strictly optional and requested on demand with a clear explanation:

| Permission / Role | Required? | Purpose |
| :--- | :---: | :--- |
| **`RoleManager.ROLE_CALL_SCREENING`** | Yes | Lets Android consult VetoRing before ringing an incoming call. |
| `READ_PHONE_STATE` &amp; `READ_PHONE_NUMBERS` | Optional | Detects active SIM slots, carriers, and eSIM profiles for per-SIM rules. |
| `READ_CONTACTS` | Optional | Checks *"Except my Contacts"* and imports numbers from your address book. *(On Android 11+, Android does not pass saved contacts to `CallScreeningService` unless this permission is granted.)* |
| `POST_NOTIFICATIONS` *(Android 13+)* | Optional | Displays quiet local notifications when a call is blocked or silenced. |
| `INTERNET` / `READ_CALL_LOG` | **Never used** | Explicitly omitted from `AndroidManifest.xml`. |

---

## Building from Source

- **Requirements:** Android 11+ (`minSdk = 30`, `compileSdk = 36`, `targetSdk = 36`), **OpenJDK 17**, and Android SDK (`platforms;android-36`).
- Clone the repository and configure `local.properties` (or `ANDROID_HOME`) pointing to your Android SDK:

```bash
# Run unit tests and build debug APK
./gradlew testDebugUnitTest assembleDebug

# Build release APK & AAB (unsigned if keystore.properties is absent)
./gradlew assembleRelease bundleRelease
```

If `keystore.properties` is not present in the root directory, Gradle still builds clean unsigned release artifacts suitable for local verification, CI, or reproducible builds.

---

## Translations & Contributing

[![Translation Status](https://hosted.weblate.org/widget/vetoring/app/svg-badge.svg)](https://hosted.weblate.org/projects/vetoring/)

Community translations are welcome! VetoRing uses [**Hosted Weblate**](https://hosted.weblate.org/projects/vetoring/) for continuous localization of the app UI and store listings (see [`docs/WEBLATE.md`](docs/WEBLATE.md) for component setup and validation):

- **App UI strings (Weblate):** `app/src/main/res/values/strings.xml` (English source), `app/src/main/res/values-<lang>/strings.xml`, and `app/src/main/res/xml/locales_config.xml`.
- **Store metadata (Weblate):** `fastlane/metadata/android/<locale>/` (`title.txt`, `short_description.txt`, `full_description.txt`, `changelogs/`).
- **README translations (Git PRs):** `README.md` (English source) and `README.<locale>.md` at the repository root (for example, [`README.es-ES.md`](README.es-ES.md)).

When translating, please keep wording **gender-neutral and inclusive** without assuming the user's gender.

---

## Open Distribution, Accessibility & Standards

- **Keep Android Open:** VetoRing supports open Android app distribution and users' freedom to install software from independent sources. Learn more at [keepandroidopen.org](https://keepandroidopen.org/).
- **Open Distribution (`DMA`):** VetoRing is published with reproducible APK builds (without encrypted Google dependency metadata) via GitHub Releases and F-Droid alongside Google Play, with no automatic installer restrictions.
- **Accessibility:** Designed to aim for the highest practical level of universal accessibility, voluntarily aligning with European standard **UNE-EN 301 549**, the **European Accessibility Act (EAA, Directive 2019/882 / Spain Law 11/2023)**, **WCAG 2.2 AA/AAA**, and **W3C COGA** guidelines.
- **Security & Voluntary `CRA` Alignment:** Although purely non-commercial free software is exempt from commercial obligations under the **EU Cyber Resilience Act (CRA, Regulation (EU) 2024/2847)**, VetoRing voluntarily adopts its technical practices (security by design, offline minimal permissions, SHA-256 checksums, signed releases, and private vulnerability reporting).

---

## Documentation, Privacy & License

- **Changelog:** [`CHANGELOG.md`](CHANGELOG.md)
- **Localization & Weblate Guide:** [`docs/WEBLATE.md`](docs/WEBLATE.md)
- **Privacy Policy:** [`PRIVACY.md`](PRIVACY.md) · [`https://vetoring.app/privacy`](https://vetoring.app/privacy)
- **License:** [`LICENSE`](LICENSE) (GNU GPL-3.0)
- **Official Website & Contact:** [`https://vetoring.app/`](https://vetoring.app/) · `hello@velkipo.dev`
