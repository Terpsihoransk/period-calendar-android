# Мой цикл

Android-приложение для отслеживания менструального цикла: календарь, прогноз следующих циклов и овуляции, симптомы и настроение, статистика, напоминания и синхронизация между устройствами через Google Drive.

Публикация в RuStore: [docs/RUSTORE.md](docs/RUSTORE.md) · Политика конфиденциальности: [docs/PRIVACY.md](docs/PRIVACY.md)

Приложение написано с нуля на Kotlin + Jetpack Compose. Это не копия чужого продукта: использованы только общие идеи из категории трекеров цикла.

| Календарь | Запись дня | Статистика |
|---|---|---|
| ![Календарь](docs/screenshots/calendar-light.png) | ![Запись дня](docs/screenshots/day-editor.png) | ![Статистика](docs/screenshots/stats.png) |

Тёмная тема:

| Тёмная тема |
|---|
| ![Тёмная тема](docs/screenshots/calendar-dark.png) |

Скриншоты сделаны на эмуляторе с демонстрационными данными.

## Возможности

- **Календарь** — отметка дней менструации, интенсивность, предполагаемые дни следующей менструации, овуляция и фертильное окно. При отметке первого дня следующие дни подставляются по средней длительности (можно отключить в карточке дня), а всю менструацию можно снять одним действием.
- **Прогноз** — по среднему значению длин завершённых циклов. Овуляция считается как «следующее начало − 14 дней», фертильное окно — 5 дней до и 1 день после овуляции.
- **Запись дня** — настроение, симптомы, заметка, базальная температура.
- **Статистика** — средняя длина цикла и менструации, вариабельность, график длин циклов, история.
- **Напоминания** — за N дней до предполагаемой менструации и ежедневная запись. Работают через WorkManager, переживают перезагрузку.
- **Экспорт/импорт** — резервная копия в JSON через системный файловый диалог.
- **Google-аккаунт и синхронизация** — вход через Credential Manager, данные хранятся в скрытой папке Google Drive (`appDataFolder`), слияние по датам с правилом «побеждает более новая запись».

## Технологии

| Слой | Что используется |
|---|---|
| UI | Jetpack Compose, Material 3, тёмная/светлая тема |
| Хранение | Room, DataStore Preferences |
| Фон | WorkManager |
| Сеть | OkHttp, Google Drive REST API |
| Авторизация | Credential Manager + Google Identity Services |
| Сборка | AGP 9.2, Kotlin 2.3.21, Gradle 9.4.1, minSdk 26, targetSdk 37 |

## Сборка

Требуется JDK 17+ (удобно использовать JBR из Android Studio) и Android SDK с платформой 37.

```bash
git clone https://github.com/Terpsihoransk/period-calendar-android.git
cd period-calendar-android

# необязательно: Google-вход и синхронизация
cp config.properties.example config.properties
# и впишите WEB_CLIENT_ID, см. docs/GOOGLE_SETUP.md

./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

На Windows — `gradlew.bat` вместо `./gradlew`.

APK: `app/build/outputs/apk/debug/app-debug.apk`.

Установка на подключённое устройство:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`local.properties` с путём к SDK создаётся Android Studio автоматически. Без `config.properties` приложение собирается и работает локально, просто без синхронизации.

Release-подпись настраивается через `keystore.properties` (см. `keystore.properties.example` и раздел ниже). Файлы `config.properties`, `keystore.properties` и сам keystore в репозиторий не попадают.

## Настройка Google-входа и синхронизации

Синхронизация выключена, пока не задан OAuth client ID. Подробная пошаговая инструкция со скриншот-путями, проверкой и таблицей ошибок: **[docs/GOOGLE_SETUP.md](docs/GOOGLE_SETUP.md)**.

Коротко:

1. Включите **Google Drive API** в [Cloud Console](https://console.cloud.google.com/apis/library/drive.googleapis.com).
2. Создайте **Android OAuth client**: package `com.periodcal.app` и SHA‑1 вашей подписи (как получить — в [docs/GOOGLE_SETUP.md](docs/GOOGLE_SETUP.md)).
3. Создайте **Web application OAuth client** (пустые origins/redirect).
4. Впишите Client ID **веб-клиента** в `config.properties`:
   ```properties
   WEB_CLIENT_ID=1234567890-xxxxxxxx.apps.googleusercontent.com
   ```
5. Пересоберите APK — в настройках появится «Войти через Google».

Что синхронизируется: все записи дней, включая удаления (надгробия). Настройки цикла остаются локальными. Данные лежат в `appDataFolder` — скрытой папке приложения в Drive, недоступной другим приложениям; при удалении приложения она удаляется вместе с ним.

## Структура проекта

```
app/src/main/java/com/periodcal/app/
├── data/           Room, DataStore, резервные копии, аккаунт, статус синхронизации
├── domain/         DayRecord, Symptom, CyclePredictor (чистая логика прогноза)
├── drive/          DriveApi, SyncRepository, слияние, AutoSync
├── auth/           Credential Manager и конфигурация Google
├── notifications/  каналы, планировщик, воркеры напоминаний
├── ui/             календарь, редактор дня, статистика, настройки, тема
└── util/           даты и контекст
```

Алгоритм прогноза вынесен в `CyclePredictor` и покрыт юнит-тестами (`app/src/test/.../CyclePredictorTest.kt`), слияние синхронизации — `SyncMergeTest.kt`.

## Приватность и ограничения

- Без входа в Google данные не покидают устройство. Подробности — в [политике конфиденциальности](docs/PRIVACY.md).
- «Удалить все данные» удаляет и копию в Google Drive при следующей синхронизации.
- Прогноз носит расчётный характер и не является медицинской рекомендацией.
- Регулярные напоминания — приблизительные: WorkManager может сдвигать время запуска в целях экономии батареи.
- Приложение не предназначено для контрацепции или диагностики.

## Release-сборка и подпись

Release собирается с включёнными R8 и `shrinkResources`, поэтому APK заметно меньше debug.

Подпись настраивается локально и в репозиторий не попадает:

1. Создайте ключ:
   ```powershell
   & "$env:JAVA_HOME\bin\keytool.exe" -genkeypair -v `
     -keystore keystore\period-calendar-release.jks `
     -alias periodcal -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Скопируйте `keystore.properties.example` → `keystore.properties` и укажите пароли.
3. Соберите:
   ```powershell
   .\gradlew.bat :app:assembleRelease
   ```
   Результат: `app/build/outputs/apk/release/app-release.apk`.

Важно:

- Файлы `keystore.properties`, `keystore/` и `config.properties` в `.gitignore`. Keystore нужно хранить отдельно и делать резервные копии: без него нельзя выпускать обновления (кроме случая Play App Signing).
- Debug- и release-APK подписаны разными ключами, поэтому один поверх другого не установится: сначала удалите debug-версию (данные пропадут — сделайте экспорт).
- Для release нужен **отдельный Android OAuth client** с SHA‑1 релизного сертификата: Google сверяет подпись APK.
- При публикации через Play с **Play App Signing** Google переподписывает приложение. Тогда для входа нужен SHA‑1 из **Play Console → Test and release → App integrity → App signing key certificate**, а не только SHA‑1 upload-ключа.

## Лицензия

Проект распространяется под лицензией [MIT](LICENSE).

## Что можно добавить дальше

- Учёт приёма таблеток и индивидуальных напоминаний.
- Виджет календаря на главный экран.
- PIN/биометрия для входа в приложение.
- Синхронизация настроек и пользовательских симптомов.
- Локализация на английский язык.
