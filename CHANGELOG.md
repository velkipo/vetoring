# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [1.0.2] - 2026-12-23

### Changed
- Updated `compileSdk` and `targetSdk` to Android 16 (API 36) to meet Google Play requirements.
- Adopted the standard monotonic `versionCode` scheme (`10002` for `1.0.2`).
- Added localized `es-ES` feature graphic (`1024×500`) and release notes for `10002` in Fastlane metadata.

## [1.0.1] - 2026-12-07

### Changed
- Excluded encrypted Google dependency metadata from APKs (`dependenciesInfo.includeInApk = false`) for F-Droid and reproducible builds, while keeping it in Android App Bundles (`includeInBundle = true`) for Google Play Console.

## [1.0.0] - 2026-12-07

### Added
- 100% offline Android call screener using `CallScreeningService` (`ROLE_CALL_SCREENING`) without `INTERNET` or `READ_CALL_LOG` permissions.
- Global and per-SIM / eSIM rule profiles (`SIM 1`, `SIM 2`, and detected eSIM profiles).
- Flexible blocking (hidden/private numbers, blacklist, or all calls) with Contact, Whitelist, and double-condition repeat-call exceptions (`N` calls within `MM:SS`).
- Multiple active or inverted time schedules per profile, including overnight ranges.
- Blacklist and whitelist rules with exact, prefix, suffix, substring, and wildcard (`*`, `?`) matching, live tester, and conflict prevention.
- Built-in rule simulator (number, SIM, contact state, repeat call, weekday, and time).
- Local call history with search, result/SIM filters, one-tap list actions, and configurable retention.
- Local JSON backup and restore via Android's system file picker (`SAF`), plus optional debug log export.
- Material 3 Expressive UI with automatic Light/Dark themes, optional Dynamic Color (Material You), and English (`en`) / Spanish (`es-ES`) localization.
- Guided 3-step onboarding and dedicated Permissions and Battery/Background settings screens.
