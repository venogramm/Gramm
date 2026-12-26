# Gramm — Smart Nutrition & Food Diary for Android

[Русский](README_RU.md) · [Home](README.md) · [Changelog](CHANGELOG.md) · [Privacy](PRIVACY.md) · [Security](SECURITY.md)

[![Android CI](https://github.com/venogramm/gramm/actions/workflows/android-ci.yml/badge.svg)](https://github.com/venogramm/gramm/actions/workflows/android-ci.yml)

**Gramm** is an offline-first Android nutrition diary built with Kotlin and Jetpack Compose for tracking calories, macronutrients, micronutrients, beverages, recipes, and body measurements — without mandatory accounts, subscriptions, or analytics trackers.

## Development Stage

Current version: **`0.1.0-beta.1` (First Public Beta)**.  
Gramm is packaged as a signed Universal Release APK for early testing. Please report bugs, crashes, or UI issues through [GitHub Issues](https://github.com/venogramm/gramm/issues).

## Key Features

- **6-Stage Onboarding & Evidence-Based Calculator**: Mifflin–St Jeor (1990) BMR (including transparent range/midpoint when sex is declined), non-double-counted NEAT + net-MET exercise TDEE, EFSA/ISSN protein targets with adjusted body weight for BMI ≥ 30, NASEM AMDR fat/carb bounds, safety guardrails (<18, pregnancy/lactation, therapeutic diets), goal history, and a "How my goals are calculated" breakdown.
- **Food Diary & Unified Calendar**: Customizable meal slots, synchronized date strip and calendar dialog, favorites, history, quick editing, and day-to-day navigation.
- **Offline Food Catalog & Open Food Facts API v2**: Over 280 curated offline foods (unknown micronutrients remain explicitly unknown rather than zeroed), custom food creation, and optional lookup via Open Food Facts API v2.
- **Barcode Scanner (CameraX + ML Kit)**: Retail formats (`EAN-13`, `EAN-8`, `UPC-A`, `UPC-E`, `CODE-128`), leading-zero preservation, GS1 Modulo-10 check-digit verification, torch toggle, tap-to-focus, portion confirmation sheet, and not-found recovery flows.
- **Recipes & Raw/Cooked Weight**: Multi-ingredient recipes with cooking yield adjustments.
- **Hydration & Beverage Logging**: Water, coffee, tea, milk, and other drinks tracked with hydration factors and accurate calorie accounting.
- **Weight, Measurements & Charts**: Body-weight and measurement trends with recalculation prompts when weight changes significantly.
- **Local Reminders**: Meal, hydration, and weigh-in reminders rescheduled across device reboots.
- **Localization & Customization**: Full Russian and English UI without mixed strings, dark/OLED/light themes, Material You dynamic color (Android 12+), customizable progress indicator styles, and 6 original nutrition/precision app icons.
- **Local Export & Backup**: Export your records locally to JSON or CSV.

## Installing the Beta APK

1. Download `Gramm-0.1.0-beta.1-universal-release.apk` from [GitHub Releases](https://github.com/venogramm/gramm/releases).
2. Optionally verify its `SHA-256` checksum using `Gramm-0.1.0-beta.1-universal-release.apk.sha256`.
3. Enable installation from unknown sources for your browser or file manager if Android prompts you.
4. Install and launch **Gramm**.
5. Report any issues via [GitHub Issues](https://github.com/venogramm/gramm/issues).

## System Requirements

- **Android**: 8.0 (API 26) or newer (targeting Android 15 / API 35).
- **Supported ABIs**: Universal APK (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`).
- **Internet**: Optional; used only for Open Food Facts API v2 product/barcode lookup.
- **Camera**: Optional; used only for barcode scanning.

## Screenshots

Real device screenshots will be added after on-device verification of Beta 1. Concept mockups are intentionally omitted.

## Known Limitations (Beta 1)

- Automated verification covers Release APK assembly, R8 minification, Android Lint, and 46 JVM/Robolectric tests; live CameraX scanning, torch, tap-to-focus, launcher icon switching across OEM launchers, and OEM battery-optimization behavior require real-device verification.
- Gramm has not undergone official Google Play review.
- AI food recognition and Premium subscriptions are intentionally not part of Gramm.

## Security & Privacy

- All diary entries, profiles, measurements, and settings are stored locally in Android app-private storage (Room SQLite, `android:allowBackup="false"`).
- No analytics, ad, or crash-reporting SDKs are included.
- Network requests are strictly HTTPS (`android:usesCleartextTraffic="false"`) and limited to Open Food Facts API v2 when searching or scanning barcodes.
- See [PRIVACY.md](PRIVACY.md) and [SECURITY.md](SECURITY.md) for full details.

## Building from Source

```bash
./gradlew testDebugUnitTest lintRelease assembleDebug
```

To build a signed Release APK locally, copy `keystore.properties.example` to `keystore.properties` (gitignored) or export `GRAMM_KEYSTORE_PATH`, `GRAMM_KEYSTORE_PASSWORD`, `GRAMM_KEY_ALIAS`, and `GRAMM_KEY_PASSWORD`, then run:

```bash
./gradlew assembleRelease
```

## License

A public source-code license has not yet been selected by the project owner (all rights reserved until a `LICENSE` file is explicitly added). Third-party library and open-data notices are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
