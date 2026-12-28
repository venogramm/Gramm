# Changelog / История изменений

## [0.1.0-beta.2] - 2026-12-28

### Added
- Water reminders moved into Hydration (`WaterRemindersCard`) and meal reminders moved into Diary (`MealRemindersCard`); Settings now focuses strictly on system notification permissions, diagnostics, global mute, and quick links.
- Unified one-time Android 13+ `POST_NOTIFICATIONS` permission rationale dialog after onboarding (non-blocking on denial, never repeats, never fires blocked notifications).
- System locale auto-detection (RU/EN with EN fallback) and pre-onboarding `RU | EN` language switcher in `OnboardingScreen` with persistent manual override.
- Fiber (`Клетчатка` / `Fiber`) integrated into Macronutrients across Dashboard, Diary, Food Log sheet, Daily Goals settings, and Biochemical top section.
- Russian-market offline catalog expansion (`ExpandedRussianMarketCatalogV6`, +108 everyday RF foods, zero fabricated micronutrients).
- `OpenFoodFactsClient` upgraded to prioritize `ru.openfoodfacts.org` with `world.openfoodfacts.org` fallback, pagination, 5-minute TTL cache, and `429` rate-limit handling.
- Non-destructive Room `MIGRATION_4_5` (DB v4 -> v5) with composite performance indices on `food`, `meal_entry`, and `water_entry`.

### Fixed
- Eliminated unwanted rectangular focus/ripple border on `GrammSwitch` while preserving `Role.Switch`, TalkBack, keyboard focus halo, and tactile press feedback.
- Fixed color palette contrast across Light, Dark, and OLED modes (especially `Silver` in Dark/OLED and Light) via `GrammThemePaletteResolver`.
- Bound Dashboard and Onboarding brand logo (`GrammBrandLogo`) directly to the user's selected `AppIconVariant`.

All notable changes to **Gramm** are documented in this file.

## [0.1.0-beta.1] — First Public Beta (`versionCode = 6`)

### Release Engineering & Security
- Configured signed **Universal Release APK** (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`) with R8 minification and resource shrinking.
- Updated `proguard-rules.pro` to preserve `kotlinx.serialization` export models (`com.gramm.app.data.export.**`), Room entities/DAOs/converters, domain enums, CameraX, and ML Kit Barcode classes.
- Hardened `AndroidManifest.xml` with `android:usesCleartextTraffic="false"` (in addition to `android:allowBackup="false"`).
- Removed obsolete `.env.example` referencing deprecated AI/billing fields and added `keystore.properties.example`.
- Added bilingual repository documentation (`README.md`, `README_RU.md`, `README_EN.md`, `PRIVACY.md`, `SECURITY.md`, `CONTRIBUTING.md`, `THIRD_PARTY_NOTICES.md`), Issue/PR templates, and GitHub Actions CI/Release workflows.

### Core Product (Consolidated from Internal Milestones 1.0–5.0)
- **6-Stage User Onboarding**: Goal selection (including habit improvement & nutrition control without weight target), core metrics with transparent sex-declined range, NEAT + net-MET exercise activity model, dietary preferences, safety screening, draft persistence, and personalized summary.
- **Evidence-Based Nutrition Calculator**: Mifflin–St Jeor (1990), EFSA/ISSN protein targets (BMI ≥ 30 adjusted weight), NASEM AMDR fat/carbs, 4/9/4 reconciliation, safety lockouts, Room v4 `goal_history` table (`MIGRATION_3_4`), weight-change recalculation prompt, and "How my goals are calculated" view.
- **Barcode Scanner Overhaul**: CameraX + ML Kit restricted to retail formats (`EAN-13`, `EAN-8`, `UPC-A`, `UPC-E`, `CODE-128`), `AtomicBoolean` single-flight lock, lifecycle cleanup, GTIN leading-zero preservation, GS1 Modulo-10 validation, torch, tap-to-focus, confirmation sheet, and not-found recovery flows.
- **Food Catalog & Open Food Facts API v2**: Expanded offline catalog to 280+ curated foods (preserving `UNKNOWN` micronutrients) and upgraded remote lookups to Open Food Facts API v2.
- **UI & Branding**: Removed Dashboard FAB, unified Diary calendar with `GrammDateStrip` and `GrammCalendarDialog`, replaced switches with high-contrast `GrammSwitch`, verified live Material You dynamic color toggle, and redesigned all 6 adaptive app icons around nutrition, grams, and balance.
