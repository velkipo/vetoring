# Localization & Weblate Guide

VetoRing is structured for continuous community localization using **Weblate** (or standard Git pull requests). Android UI strings and Google Play / Fastlane store metadata map directly to Weblate components, while multilingual README files are maintained directly in Git.

---

## 1. Repository Localization Layout

| Component | Source Language File (`en`) | Translation File Mask | Notes |
| :--- | :--- | :--- | :--- |
| **Android App UI (`app`)** | `app/src/main/res/values/strings.xml` | `app/src/main/res/values-*/strings.xml` | Uses Android `-rXX` region qualifiers (e.g. `values-es-rES`). |
| **Store Metadata (`app-store`)** | `fastlane/metadata/android/en-US` | `fastlane/metadata/android/*` | `title.txt`, `short_description.txt`, `full_description.txt`, `changelogs/*.txt`. |

> **Note on README files:** `README.md` and `README.<locale>.md` (e.g. `README.es-ES.md`) live at the repository root so all relative image and doc links stay valid, and are maintained directly via Git / pull requests (the former Weblate `readme` component was removed).

App language switcher support is driven by `app/src/main/res/xml/locales_config.xml` (parsed by `AppLocaleManager.kt` on Android 11+ and `LocaleManager` on Android 13+).

---

## 2. Translator Guidelines

1. **Gender-neutral & inclusive language (mandatory):** Write all UI strings, notifications, store listings, and README translations without assuming the user's gender (use infinitives, impersonal constructions, or neutral second-person forms). Avoid `@` or `x` gender placeholders that break screen readers (TalkBack).
2. **Preserve placeholders & brand names:**
   - Keep `VetoRing` untouched in CamelCase (`app_name` is `translatable="false"`).
   - Keep `SIM` / `eSIM` acronyms invariable in languages where acronyms do not pluralize (for example in Spanish: *«todas las tarjetas SIM»*, *«las eSIM»*).
   - Keep format specifiers (`%1$s`, `%1$d`, `%2$s`, `%d`) exact.
3. **Play Store length limits (Fastlane component):**
   - `title.txt`: **≤ 30** characters
   - `short_description.txt`: **≤ 80** characters
   - `full_description.txt`: **≤ 4000** characters
   - `changelogs/*.txt`: **≤ 500** characters
4. **README translations are maintained directly in Git:** `README.md` and `README.<locale>.md` are not managed by Weblate; submit or edit README translations directly via Git pull requests.

---

## 3. Exact Weblate Component Configuration

When creating the project on Weblate (for example on Hosted Weblate under GNU GPL-3.0), configure the repository URL and these two components (Component 2 can reuse Component 1's repository via `weblate://<project-slug>/app`), plus the project glossary (`https://hosted.weblate.org/projects/vetoring/glossary/`):

### Component 1: `app` (Android UI Strings)
- **URL:** `https://hosted.weblate.org/projects/vetoring/app/`
- **File format:** `Android String Resource` (`aresource`)
- **File mask:** `app/src/main/res/values-*/strings.xml`
- **Monolingual base language file:** `app/src/main/res/values/strings.xml`
- **Template for new translations:** `app/src/main/res/values/strings.xml`
- **Language mapping:** Android qualifiers (`es-rES` ↔ `es_ES`) are handled natively by `aresource`.
- **Recommended add-ons:**
  - *Squash Git commits* (per author/language)
  - *Cleanup translation files*

### Component 2: `app-store` (Fastlane / Google Play)
- **URL:** `https://hosted.weblate.org/projects/vetoring/app-store/`
- **File format:** `App store metadata files` (`appstore`)
- **File mask:** `fastlane/metadata/android/*`
- **Monolingual base language file:** `fastlane/metadata/android/en-US`
- **Template for new translations:** `fastlane/metadata/android/en-US`
- **Source language:** `en_US` (or configure project language alias `en-US`)
- **Optional check / key filter:** Mark older `changelogs/*.txt` keys read-only via Weblate key filters if you only want translators focusing on the latest changelog and store descriptions.

### `.weblate` file for `wlc` CLI
The repository root includes `.weblate` pointing `wlc` to the live project (`https://hosted.weblate.org/projects/vetoring/`):

```ini
[weblate]
url = https://hosted.weblate.org/api/
translation = vetoring/app
```

---

## 4. Maintainer Checklist After Merging a New Language

Whenever Weblate (or a contributor PR) adds or updates a translation:

1. **Run the localization validator:**
   ```bash
   python3 scripts/check_l10n.py
   ```
   Verifies valid XML, placeholder parity against `values/strings.xml`, Fastlane Play Store length caps, `README.*.md` links, and alignment with `locales_config.xml`.
2. **Expose completed languages in the in-app picker:**
   Once a language reaches reliable coverage (for example **≥ 80 %** reviewed), add its BCP-47 tag (e.g. `<locale android:name="fr" />` or `<locale android:name="pt-BR" />`) to [`app/src/main/res/xml/locales_config.xml`](../app/src/main/res/xml/locales_config.xml). `AppLocaleManager` discovers it automatically—no Kotlin code changes are required.
3. **Update the README language bar (if adding a `README.<locale>.md`):**
   When a new `README.<locale>.md` is contributed via Git, add its link to the top switcher row across the README files.
4. **Run Android unit tests & build check:**
   ```bash
   ./gradlew testDebugUnitTest compileDebugKotlin
   ```
