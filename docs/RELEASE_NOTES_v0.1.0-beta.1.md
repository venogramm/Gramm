# Gramm Beta 1 — First Public Release (`v0.1.0-beta.1`)

> **Важно / Notice:** Это первая публичная **Beta**-версия Gramm, а не финальный стабильный релиз. Если вы обнаружите ошибку, пожалуйста, сообщите о ней в [GitHub Issues](https://github.com/venogramm/gramm/issues).  
> This is the first public **Beta** release of Gramm, not a final stable release. Please report bugs or issues via [GitHub Issues](https://github.com/venogramm/gramm/issues).

---

## Русский

### Что нового в Beta 1
- **Подписанный Universal Release APK**: одна сборка для `arm64-v8a`, `armeabi-v7a`, `x86` и `x86_64` с включённой оптимизацией R8 и сжатием ресурсов (`isDebuggable = false`).
- **Новая 6-этапная анкета пользователя**: цели без привязки к весу, прозрачный расчёт диапазона BMR при отказе указать пол, раздельный учёт NEAT и тренировок (`net MET`), скрининг безопасности и сохранение черновика.
- **Научно обоснованный расчёт КБЖУ**: Миффлин–Сан Жеор (1990), нормы белка EFSA/ISSN (коррекция веса при ИМТ ≥ 30), рамки NASEM AMDR, сверка 4/9/4, история целей (`goal_history`) и окно «Как рассчитаны мои цели».
- **Обновлённый сканер штрих-кодов**: CameraX + ML Kit с розничными форматами (`EAN-13`, `EAN-8`, `UPC-A`, `UPC-E`, `CODE-128`), сохранением ведущих нулей, проверкой GS1 Modulo-10, фонариком, фокусом по нажатию и сценариями восстановления.
- **База продуктов и Open Food Facts API v2**: более 280 встроенных оффлайн-продуктов (без подмены неизвестных нутриентов нулями) и поиск через Open Food Facts API v2.
- **Обновлённый интерфейс**: убран FAB с главного экрана, объединённый календарь дневника, кастомные переключатели `GrammSwitch`, поддержка Material You и 6 новых адаптивных иконок приложения.

### Системные требования
- Android 8.0 (API 26) и выше (целевая версия — Android 15 / API 35).
- Архитектуры: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` (Universal APK).

### Установка
1. Скачайте `Gramm-0.1.0-beta.1-universal-release.apk` ниже из раздела Assets.
2. При необходимости сверьте контрольную сумму `SHA-256`.
3. Разрешите установку из выбранного источника, если Android запросит разрешение.
4. Установите APK и запустите **Gramm**.
5. Сообщите об ошибке через [GitHub Issues](https://github.com/venogramm/gramm/issues), если столкнётесь с проблемой.

### Известные ограничения
- Сборка прошла автоматические unit/Robolectric-тесты (46/46), Android Lint (0 ошибок) и проверку подписи `apksigner`, но камера CameraX, фонарик, тап-фокус и переключение иконки в сторонних лаунчерах требуют дополнительной проверки на реальных устройствах пользователей.
- Приложение не проходило официальную проверку Google Play.

---

## English

### Highlights in Beta 1
- **Signed Universal Release APK**: Single release APK covering `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64` with R8 minification and resource shrinking (`isDebuggable = false`).
- **6-Stage User Onboarding**: Non-weight goals, transparent sex-declined BMR range, separate NEAT + net-MET exercise model, safety screening, and draft persistence.
- **Evidence-Based Nutrition Calculator**: Mifflin–St Jeor (1990), EFSA/ISSN protein guidelines (BMI ≥ 30 adjusted weight), NASEM AMDR ranges, 4/9/4 reconciliation, `goal_history`, and "How my goals are calculated".
- **Rebuilt Barcode Scanner**: CameraX + ML Kit limited to retail formats (`EAN-13`, `EAN-8`, `UPC-A`, `UPC-E`, `CODE-128`), leading-zero preservation, GS1 Modulo-10 check digit validation, torch, tap-to-focus, and not-found recovery flows.
- **Offline Food Catalog & Open Food Facts API v2**: 280+ curated offline foods (preserving `UNKNOWN` micronutrients) and Open Food Facts API v2 integration.
- **UI Refresh**: Removed Dashboard FAB, unified Diary calendar, high-contrast `GrammSwitch`, live Material You support, and 6 redesigned adaptive app icons.

### System Requirements
- Android 8.0 (API 26) or higher (targeting Android 15 / API 35).
- ABIs: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` (Universal APK).

### Installation
1. Download `Gramm-0.1.0-beta.1-universal-release.apk` from Assets below.
2. Optionally verify the `SHA-256` checksum.
3. Allow installation from your browser/file manager if Android prompts you.
4. Install and launch **Gramm**.
5. Report any bugs via [GitHub Issues](https://github.com/venogramm/gramm/issues).

### Known Limitations
- Automated checks cover Release APK assembly, R8, Android Lint (0 errors), `apksigner` verification, and 46 JVM/Robolectric tests; live CameraX scanning, torch, tap-to-focus, and third-party launcher icon switching need broader real-device feedback during Beta.
- Gramm has not undergone official Google Play review.

---

## Build & Verification Metadata / Сведения о сборке

| Field | Value |
| :--- | :--- |
| File | `Gramm-0.1.0-beta.1-universal-release.apk` |
| Package ID | `com.gramm.app` |
| Version | `0.1.0-beta.1` (`versionCode = 6`) |
| Size | `26,104,682 bytes` (24.90 MiB) |
| ABIs | `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` |
| Signature Schemes | APK Signature Scheme v2 & v3 (RSA-4096) |
| Signer Cert SHA-256 | `588146b76f9293d8191b571812c6159891e37edfae71244a4981f572c094ec30` |
| APK SHA-256 | `10de556878ad28da41515a16cfb8a589501a0902b05d0b23340e3915422b3ffa` |
