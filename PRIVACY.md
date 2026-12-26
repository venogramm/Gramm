# Privacy Policy / Политика конфиденциальности

*Last updated / Последнее обновление: `0.1.0-beta.1`*

---

## Русский

### 1. Общие принципы
**Gramm** — локальное офлайн-приложение для учёта питания. Разработчик не ведёт учётных записей пользователей, не имеет собственных серверов для сбора данных и не встраивает сторонние SDK аналитики, рекламы или телеметрии.

### 2. Какие данные хранятся на устройстве
Все данные, которые вы вводите в Gramm — профиль (возраст, рост, вес, выбранные цели и предпочтения), записи дневника питания и жидкости, рецепты, замеры тела, настройки напоминаний и оформления — хранятся **исключительно локально** на вашем устройстве во внутреннем приватном хранилище приложения (база данных Room SQLite).

- Автоматическое облачное резервное копирование Android отключено (`android:allowBackup="false"`).
- База данных Room защищена изоляцией песочницы Android и системным шифрованием устройства (FBE/FDE); отдельное шифрование файла базы данных через SQLCipher в текущей версии **не используется**.
- Файлы локального экспорта (JSON/CSV) создаются только по вашему явному действию.

### 3. Сетевые запросы
Приложение работает без интернета. Единственный внешний сетевой клиент в коде — HTTPS-запросы (`android:usesCleartextTraffic="false"`) к публичному API **Open Food Facts** (`https://world.openfoodfacts.org/api/v2/...`):
- отправляется только поисковый запрос или отсканированный штрих-код продукта;
- персональные данные профиля, дневник питания, вес и идентификаторы пользователя **не отправляются**;
- запросы к Open Food Facts регулируются политикой конфиденциальности и условиями Open Food Facts.

### 4. Разрешения Android
- `CAMERA` — используется только при открытии сканера штрих-кодов; видеопоток обрабатывается на устройстве с помощью Google ML Kit Barcode Scanning и никуда не загружается.
- `INTERNET` и `ACCESS_NETWORK_STATE` — только для необязательного поиска продуктов и штрих-кодов в Open Food Facts API v2.
- `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `SCHEDULE_EXACT_ALARM` — для локальных напоминаний о приёмах пищи, воде и взвешивании.

### 5. Удаление данных
Вы можете в любой момент очистить данные внутри настроек приложения или удалить приложение с устройства — все локальные записи будут удалены вместе с хранилищем приложения.

---

## English

### 1. Overview
**Gramm** is an offline-first Android nutrition diary. It requires no user account, operates no developer backend servers, and includes no analytics, advertising, or crash-reporting SDKs.

### 2. Data Stored Locally on Your Device
All information you enter — profile parameters (age, height, weight, goals, preferences), food and beverage logs, recipes, body measurements, reminder schedules, and theme settings — is stored **locally on your device** in Android app-private internal storage (Room SQLite database).

- Android Auto Backup is disabled (`android:allowBackup="false"`).
- Local Room database files rely on Android app-sandbox isolation and OS-level device encryption; separate database-level encryption (such as SQLCipher) is **not** implemented in this Beta.
- Local export files (JSON/CSV) are created only when you explicitly request an export.

### 3. Network Activity
Gramm works offline. The only external network client in the codebase performs HTTPS requests (`android:usesCleartextTraffic="false"`) to the public **Open Food Facts API v2** (`https://world.openfoodfacts.org/api/v2/...`):
- Only the product search query or scanned barcode is transmitted.
- Your profile, diary entries, body measurements, and user identifiers are **never transmitted**.
- Requests to Open Food Facts are subject to Open Food Facts' own privacy notice and terms.

### 4. Android Permissions
- `CAMERA` — used strictly while the barcode scanner screen is open; frames are processed on-device via Google ML Kit Barcode Scanning and are never uploaded.
- `INTERNET` & `ACCESS_NETWORK_STATE` — used only for optional Open Food Facts API v2 product/barcode lookup.
- `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `SCHEDULE_EXACT_ALARM` — used strictly for local meal, hydration, and weigh-in reminders.

### 5. Deleting Your Data
You can clear all data from the in-app settings or uninstall Gramm at any time; all app-private data is removed with the app.
