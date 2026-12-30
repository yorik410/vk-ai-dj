# VK AI DJ

Android-приложение для формирования музыкальных подборок из медиатеки VK.

## Что реализовано в 0.2.0

- Подключение к VK Music API через совместимый токен сессии.
- Загрузка до 1000 треков из личной медиатеки.
- Ранжирование треков по настроению/энергии из текстового запроса.
- Создание плейлиста VK с выбранными аудиозаписями.
- Открытие созданного плейлиста по ссылке вида `https://vk.com/music/playlist/<owner_id>_<playlist_id>`.
- Токен хранится локально в зашифрованном виде через Android Keystore.

## Важные ограничения

VK Music использует закрытый внутренний API. Обычный токен публичного standalone-приложения не гарантирует доступ к музыке; документация актуальных клиентов указывает на токен, получаемый при авторизации клиента VK Музыки. API может измениться без предупреждения. Ошибки VK показываются в интерфейсе.

В этой версии нет официального OAuth-потока получения музыкального токена и нет гарантированного автоматического старта воспроизведения. После создания плейлиста приложение открывает его страницу в VK; пользователь запускает воспроизведение там. Не вставляй пароль VK и не отправляй токены в чат или GitHub.

Подбор пока эвристический по словам в названиях/исполнителях и метаданным, а не обращение к внешней LLM. Следующий шаг — проверить реальную авторизацию и контракт создания плейлиста на тестовом аккаунте.

## Сборка

Нужны JDK 17 и Android SDK 35:

```bash
gradle testDebugUnitTest
gradle assembleDebug
```

GitHub Actions публикует артефакт `vk-ai-dj-debug-apk` после успешной сборки.

## VK Android registration

The Android application ID is `ru.vkai.dj`. The GitHub Actions workflow runs `:app:signingReport` and prints the SHA-1 fingerprint for the debug signing certificate. Copy the SHA-1 from the `Print Android package and signing SHA-1` step when registering the Android client. This fingerprint is for the debug APK produced by CI; a separately signed release APK will have a different fingerprint.
