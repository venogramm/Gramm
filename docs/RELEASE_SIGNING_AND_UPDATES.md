# Release Signing & Future Updates / Подпись релизов и выпуск обновлений

## Русский

### Почему release keystore критически важен
Android проверяет подпись приложения при каждом обновлении. Если вы потеряете файл release keystore или подпишите `0.1.0-beta.2` другим ключом, пользователи **не смогут обновить** `0.1.0-beta.1` поверх без полного удаления приложения (и потери локального дневника).

### Как безопасно хранить ключ
1. Храните файл `gramm-release.jks` и данные доступа (`storePassword`, `keyAlias`, `keyPassword`) **вне Git-репозитория** — в менеджере паролей (например, Bitwarden / 1Password / KeePassXC) и на зашифрованном резервном носителе.
2. Никогда не добавляйте `.jks`, `.keystore`, `keystore.properties` или пароли в коммиты, Issues, PR или логи.

### Настройка GitHub Secrets для автоматической релизной сборки
В репозитории `Settings -> Secrets and variables -> Actions` добавьте 4 секрета:
- `GRAMM_KEYSTORE_BASE64` — содержимое `gramm-release.jks` в Base64 (без переносов строк)
- `GRAMM_KEYSTORE_PASSWORD` — пароль хранилища
- `GRAMM_KEY_ALIAS` — алиас ключа (`gramm-release`)
- `GRAMM_KEY_PASSWORD` — пароль ключа

### Выпуск следующего обновления Beta
1. Увеличьте `versionCode` (+1, например `7`) и `versionName` (например `0.1.0-beta.2`) в `app/build.gradle.kts`.
2. Обновите `CHANGELOG.md` и проверьте `./gradlew testDebugUnitTest lintRelease`.
3. Создайте аннотированный тег (`git tag -a v0.1.0-beta.2 -m "Gramm Beta 2"`) и отправьте его в GitHub — workflow `Release Beta APK` соберёт и проверит подписанный Universal Release APK тем же ключом.

---

## English

### Why the Release Keystore Matters
Android enforces signing-certificate continuity on app upgrades. Losing `gramm-release.jks` or signing a future Beta with a different key prevents existing users from upgrading in place without uninstalling (and losing local diary data).

### Backup Best Practices
1. Keep `gramm-release.jks` and its credentials (`storePassword`, `keyAlias`, `keyPassword`) **outside Git** in a password manager and an encrypted offline backup.
2. Never commit `.jks`, `.keystore`, `keystore.properties`, or credentials to Git or paste them in logs/issues.

### GitHub Actions Secrets
Configure these 4 repository secrets under `Settings -> Secrets and variables -> Actions`:
- `GRAMM_KEYSTORE_BASE64` — Base64-encoded `gramm-release.jks`
- `GRAMM_KEYSTORE_PASSWORD` — Keystore password
- `GRAMM_KEY_ALIAS` — Key alias (`gramm-release`)
- `GRAMM_KEY_PASSWORD` — Key password

### Shipping the Next Beta Update
1. Increment `versionCode` (+1) and update `versionName` (e.g., `0.1.0-beta.2`) in `app/build.gradle.kts`.
2. Update `CHANGELOG.md` and verify `./gradlew testDebugUnitTest lintRelease`.
3. Push an annotated tag (`v0.1.0-beta.2`) to trigger `Release Beta APK` with the same signing key.
