# Contributing to Gramm / Участие в разработке

## Русский

Спасибо за интерес к **Gramm**!

### Как сообщить об ошибке или предложить улучшение
- Для багов используйте шаблон **Bug Report** в [GitHub Issues](https://github.com/venogramm/gramm/issues) — укажите версию Android, модель устройства, версию Gramm и шаги воспроизведения.
- Для предложений используйте шаблон **Feature Request**.

### Локальная сборка и проверка перед Pull Request
Требуется **JDK 17** и Android SDK (`compileSdk = 35`).

```bash
./gradlew testDebugUnitTest lintRelease assembleDebug
```

### Основные правила
- Сохраняйте концепцию Gramm: офлайн-приоритет, без обязательной регистрации, без ИИ-функций и подписки Premium.
- Не подменяйте отсутствующие нутриенты нулями (`NutrientValueStatus.UNKNOWN`).
- Поддерживайте 100% паритет строковых ресурсов в `values/strings.xml`, `values-en/strings.xml` и `values-ru/strings.xml` (проверяется `LocalizationAuditTest`).
- Никогда не коммитьте keystore, пароли, `keystore.properties`, `local.properties` или `.env`.

---

## English

Thank you for your interest in **Gramm**!

### Reporting Bugs & Suggesting Features
- Use the **Bug Report** template in [GitHub Issues](https://github.com/venogramm/gramm/issues) and include your Android version, device model, app version, and reproduction steps.
- Use the **Feature Request** template for improvements.

### Local Verification Before Opening a Pull Request
Requires **JDK 17** and Android SDK (`compileSdk = 35`).

```bash
./gradlew testDebugUnitTest lintRelease assembleDebug
```

### Guidelines
- Keep Gramm's core principles: offline-first, no mandatory account, no AI features, and no Premium subscription.
- Never replace unknown micronutrients with zero (`NutrientValueStatus.UNKNOWN`).
- Keep `values/strings.xml`, `values-en/strings.xml`, and `values-ru/strings.xml` in 100% key parity (enforced by `LocalizationAuditTest`).
- Never commit keystores, passwords, `keystore.properties`, `local.properties`, or `.env`.
