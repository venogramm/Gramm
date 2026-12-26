# Security Policy / Политика безопасности

## Reporting a Vulnerability / Сообщение об уязвимости

**Русский:**  
Если вы обнаружили проблему безопасности в Gramm, пожалуйста, **не публикуйте** подробности эксплуатации в открытом Issue. Используйте приватное сообщение об уязвимости через **GitHub Security Advisories** (`Security` -> `Report a vulnerability` в репозитории) или откройте минимальное обращение с просьбой связаться приватно.

**English:**  
If you discover a security vulnerability in Gramm, please **do not** disclose exploit details in a public Issue. Report it privately via **GitHub Security Advisories** (`Security` -> `Report a vulnerability` in this repository).

## Supported Versions / Поддерживаемые версии

| Version | Supported |
| :--- | :--- |
| `0.1.0-beta.1` | Yes (Current Beta) |

## Release APK Verification / Проверка подписи Release APK

Official Beta releases are signed with an RSA-4096 release certificate (APK Signature Scheme v2 & v3). You can verify any downloaded APK with `apksigner` and `sha256sum`:

```bash
apksigner verify --verbose --print-certs Gramm-0.1.0-beta.1-universal-release.apk
sha256sum -c Gramm-0.1.0-beta.1-universal-release.apk.sha256
```

- **Expected Package ID:** `com.gramm.app`
- **Expected Signer Certificate SHA-256 Digest:**  
  `588146b76f9293d8191b571812c6159891e37edfae71244a4981f572c094ec30`

## Security Posture / Меры безопасности

- `android:debuggable="false"` enforced in Release builds.
- `android:allowBackup="false"` and `android:usesCleartextTraffic="false"` in `AndroidManifest.xml`.
- R8 minification and resource shrinking enabled for Release builds.
- No telemetry, ad SDKs, or cleartext HTTP endpoints.
- Signing keystores, passwords, and local properties are strictly excluded from Git via `.gitignore` and verified in CI.
