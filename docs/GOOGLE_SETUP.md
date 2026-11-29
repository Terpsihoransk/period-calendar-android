# Настройка Google-входа и синхронизации

Приложению нужны три вещи в Google Cloud:

1. включённый **Google Drive API**;
2. **Android OAuth client** — Google по нему проверяет, что запрос пришёл из вашего APK (package name + SHA‑1 подписи);
3. **Web OAuth client** — его Client ID приложение передаёт в Credential Manager как `serverClientId`.

Оба OAuth-клиента должны находиться **в одном проекте**. В `config.properties` попадает **только Client ID веб-клиента**.

---

## Вариант A. Переиспользовать существующий проект (быстрее всего)

Подходит, если у вас уже есть проект, где настроен вход через Google (например, проект от JavaTrener, номер `88761957620`). Drive API там уже включён.

1. Откройте [Google Cloud Console](https://console.cloud.google.com/) и в селекторе проекта сверху выберите нужный проект.
2. Проверьте Drive API: **APIs & Services → Enabled APIs & services** (или [прямая ссылка](https://console.cloud.google.com/apis/dashboard)). В списке должен быть **Google Drive API**. Если его нет — **APIs & Services → Library → Google Drive API → Enable**.
3. Перейдите в **Google Auth Platform → Clients** ([ссылка](https://console.cloud.google.com/auth/clients)).
4. Нажмите **Create client**.
   - Application type: **Android**
   - Name: `Period Calendar Android` (любое)
   - Package name: `com.periodcal.app`
   - SHA‑1 certificate fingerprint:
     ```
     C9:DC:51:6F:9A:2C:57:C7:42:09:E0:E8:2A:C7:A1:59:F0:E5:52:6D
     ```
   - **Create**.
5. Найдите в списке клиент типа **Web application** (он уже есть у проекта). Откройте его и скопируйте **Client ID** — строка вида `1234567890-xxxxxxxx.apps.googleusercontent.com`.
   Если веб-клиента нет — **Create client → Web application**, имя любое, поля Authorized JavaScript origins / redirect URIs можно оставить пустыми, **Create**, затем скопировать Client ID.
6. Откройте `config.properties` в корне проекта и впишите:
   ```properties
   WEB_CLIENT_ID=1234567890-xxxxxxxx.apps.googleusercontent.com
   ```
7. Пересоберите и установите приложение:
   ```powershell
   .\gradlew.bat :app:assembleDebug
   adb install -r app\build\outputs\apk\debug\app-debug.apk
   ```

> Android-клиент **не нужно** никуда вставлять в код. Он существует только для того, чтобы Google мог сопоставить package name и подпись APK с проектом.

---

## Вариант B. Новый проект с нуля

### 1. Создать проект

1. Откройте [console.cloud.google.com/projectcreate](https://console.cloud.google.com/projectcreate).
2. Введите название, например `period-calendar`.
3. Нажмите **Create** и дождитесь создания, затем выберите проект в селекторе сверху.

### 2. Включить Google Drive API

1. Откройте [console.cloud.google.com/apis/library/drive.googleapis.com](https://console.cloud.google.com/apis/library/drive.googleapis.com).
2. Убедитесь, что выбран ваш проект.
3. Нажмите **Enable** (Включить). Через минуту статус станет «API enabled».

### 3. Настроить Google Auth Platform

1. Откройте **Google Auth Platform → Overview** ([ссылка](https://console.cloud.google.com/auth/overview)) и нажмите **Get started**.
2. Заполните шаги мастера:
   - **App information**: App name — `Календарь цикла` (или своё), User support email — ваш e-mail.
   - **Audience**: выберите **External** (для личного проекта; см. примечание про Personal mode ниже).
   - **Contact information**: ваш e-mail.
   - Примите соглашение и нажмите **Create**.
3. Если проект остался в статусе **Testing** (это нормально для личного использования), добавьте свой аккаунт в тестовые пользователи:
   - **Google Auth Platform → Audience** ([ссылка](https://console.cloud.google.com/auth/audience));
   - блок **Test users → Add users**;
   - введите свой Gmail и сохраните.
   Без этого при входе будет ошибка `access_denied`.

### 4. Добавить scope

1. Откройте **Google Auth Platform → Data access** ([ссылка](https://console.cloud.google.com/auth/scopes)).
2. Нажмите **Add or remove scopes**.
3. В поле «Manually add scopes» вставьте:
   ```
   https://www.googleapis.com/auth/drive.appdata
   ```
4. Нажмите **Add to table**, затем **Update** и **Save**.

Этот scope даёт доступ только к скрытой папке приложения в Drive (`appDataFolder`), а не ко всем файлам пользователя.

### 5. Создать Android OAuth client

1. **Google Auth Platform → Clients → Create client** ([ссылка](https://console.cloud.google.com/auth/clients/create)).
2. Application type: **Android**.
3. Заполните:
   - Name: `Period Calendar Android`
   - Package name: `com.periodcal.app`
   - SHA‑1: отпечаток вашей подписи (ниже — как получить).
4. **Create**.

Получить SHA‑1 отладочной подписи:

```powershell
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -list -v `
  -keystore "$env:USERPROFILE\.android\debug.keystore" `
  -alias androiddebugkey -storepass android -keypass android
```

В выводе нужна строка `SHA1:`. Для release-сборки понадобится SHA‑1 релизного ключа — это будет ещё один Android OAuth client.

### 6. Создать Web OAuth client

1. Снова **Clients → Create client**.
2. Application type: **Web application**.
3. Name: `Period Calendar Web`.
4. Authorized JavaScript origins и Authorized redirect URIs **оставьте пустыми** — они не нужны для нативного входа.
5. **Create** и скопируйте **Client ID** из диалога (или из списка клиентов позже).

### 7. Прописать Client ID в проект

`config.properties` в корне репозитория:

```properties
WEB_CLIENT_ID=1234567890-xxxxxxxx.apps.googleusercontent.com
```

Файл добавлен в `.gitignore` и не должен попадать в git. Client secret не нужен и не используется.

Пересоберите:

```powershell
.\gradlew.bat :app:assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

---

## Проверка

1. Откройте приложение → **Настройки → Аккаунт и синхронизация**.
2. Должна быть кнопка **«Войти через Google»**. Если вместо неё надпись «Синхронизация не настроена» — `WEB_CLIENT_ID` пустой или сборка не пересобрана.
3. Нажмите кнопку, выберите Google-аккаунт.
4. Появится экран согласия с доступом к Google Drive (папка приложения). Подтвердите.
5. После входа нажмите **«Синхронизировать»**. Статус должен смениться на «Последняя синхронизация: …».
6. Установите приложение на второе устройство с тем же аккаунтом и синхронизируйте — записи должны появиться.

Проверить, что файл действительно создан, можно через [API Explorer](https://developers.google.com/drive/api/reference/rest/v3/files/list?apix_params=%7B%22spaces%22%3A%22appDataFolder%22%2C%22fields%22%3A%22files(id%2Cname%2Csize)%22%7D):

```
GET https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&fields=files(id,name,size)
```

Там будет файл `period-calendar-state.json.gz`.

---

## Частые ошибки

| Симптом / ошибка | Причина | Что делать |
|---|---|---|
| «Синхронизация не настроена» | Пустой `WEB_CLIENT_ID` | Заполнить `config.properties`, пересобрать APK |
| `DEVELOPER_ERROR`, код `10` | Не совпали package name / SHA‑1, клиент из другого проекта, либо в `WEB_CLIENT_ID` вставлен Android-клиент | Проверить package `com.periodcal.app`, SHA‑1, что Android- и Web-клиенты в одном проекте; в конфиг — только Web Client ID |
| `access_denied`, `Error 403` | Проект в Testing, аккаунта нет в Test users; либо Personal mode и другой аккаунт | Добавить аккаунт в **Audience → Test users** или использовать аккаунт-создатель проекта |
| `Drive API has not been used in project … before or is disabled` | API не включён | Включить Google Drive API в Library |
| `invalid_client` | Неверный Client ID | Скопировать Client ID веб-клиента заново |
| Через несколько дней перестало синхронизироваться (401) | В режиме Testing авторизация живёт 7 дней | Войти заново; для постоянной работы — Personal mode или публикация приложения |
| «Приложение не проверено» | Проект в Testing/Production без верификации | Для личного использования это нормально; для публики — verification в Google |
| `redirect_uri_mismatch` | Используется веб-поток вместо нативного | Для Android этот параметр не нужен; проверить, что вход идёт через Credential Manager |
| `client_user_mismatch` | Personal mode, вход не под аккаунтом создателя | Войти под аккаунтом, создавшим Personal mode проект |

Изменения в консоли иногда применяются не сразу — от 5 минут до нескольких часов.

---

## Про Personal mode

Google предлагает [Personal mode](https://console.cloud.google.com/auth/overview/personal) для приложений «только для себя»: без верификации, без лимита тестовых пользователей и без 7-дневного истечения авторизации. Ограничение — работает только с одним Google-аккаунтом (создателя), и режим нельзя переключить на External.

Это удобно, если приложением будете пользоваться только вы. Если планируете давать его другим людям — сразу делайте проект в режиме **External** и позже проходите верификацию (для `drive.appdata` она может потребоваться при публикации).

---

## Release-сборка

Для подписанного APK/AAB Google проверяет SHA‑1 сертификата, которым подписан файл.

1. Создайте release-ключ (например, `keystore/period-calendar-release.jks`, alias `periodcal`).
2. Скопируйте `keystore.properties.example` → `keystore.properties`, укажите путь и пароли.
3. Соберите `.\gradlew.bat :app:assembleRelease`.
4. Получите SHA‑1 ключа:
   ```powershell
   keytool -list -v -keystore keystore\period-calendar-release.jks -alias periodcal
   ```
5. Добавьте его как **второй Android OAuth client** (package `com.periodcal.app`) в тот же проект, где лежит веб-клиент. Debug-клиент остаётся — он нужен для отладочных сборок.

Особенности:

- debug- и release-APK подписаны разными ключами и не устанавливаются друг поверх друга;
- храните `.jks` и `keystore.properties` в надёжном месте — без них нельзя выпускать обновления;
- если публикуете через Play с Play App Signing, Google переподписывает приложение: возьмите SHA‑1 из **Play Console → Test and release → App integrity → App signing key certificate** и создайте Android-клиент ещё и с ним.

---

## Чек-лист

- [ ] Google Drive API включён
- [ ] Создан Android OAuth client: package `com.periodcal.app` + правильный SHA‑1
- [ ] Создан (или найден) Web OAuth client
- [ ] Оба клиента в одном проекте
- [ ] `WEB_CLIENT_ID` = Client ID веб-клиента, не Android
- [ ] Для Testing добавлен тестовый пользователь
- [ ] APK пересобран после изменения `config.properties`
- [ ] В приложении выполнен вход и ручная синхронизация
- [ ] На втором устройстве данные появились
