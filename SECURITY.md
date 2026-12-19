# Политика безопасности и приватности (Security Policy)

**Kimiko Privacy** спроектирован как автономный, приватный клиентский Fabric-мод для Minecraft `1.21.11` (Recode by ShadowTLS) с жёсткой изоляцией телеметрии, аппаратной инвентаризации и каналов утечки данных.

## Поддерживаемые версии

| Версия | Статус поддержки |
| --- | --- |
| `v1.5.3-privacy` (`1.5-privacy` / `main`) | Поддерживается (актуальный релиз) |
| `<= v1.5.2-privacy` | Не поддерживается — обновитесь до `v1.5.3-privacy` |

## Архитектурные гарантии приватности

Все механизмы приватности реализованы открыто в исходном коде и могут быть проверены напрямую:

1. **Сетевая политика (`src/main/java/recovery/privacy/NetworkPolicy.java`)**:
   - Блокировка Discord webhooks (`/webhooks/` и `/webhooks`) во всех исходящих HTTP/HTTPS/WebSocket-вызовах (`HttpClient.send`, `sendAsync`, `WebSocket`, `URLConnection`, `HttpURLConnection`) для предотвращения эксфильтрации данных.
   - Запрет URI с встроенными учётными данными (`rawUserInfo != null`) и небезопасных UNC/сетевых `file://` путей.
   - Ограничение прямых TCP-подключений (`Socket.connect`) исключительно локальными loopback/any-local адресами (`isLoopbackAddress()` / `isAnyLocalAddress()`).
   - Полное подавление перечисления сетевых интерфейсов (`NetworkPolicy.noInterfaces()` возвращает пустой `Stream`) и блокировка чтения свойств `*.hwid` (`NetworkPolicy.profileSetting()`).
2. **Локальное шифрование аккаунтов без сбора MAC-адресов (`src/main/java/mods/acountswiher/ru/vidtu/ias/crypt/HardwareCrypt.java`)**:
   - Учётные данные менеджера аккаунтов (IAS) шифруются локально по схеме `PBKDF2` + `AES` со случайной 128-байтной солью и 16-байтным IV (`SecureRandom.getInstanceStrong()`).
   - Для вывода локального ключа используется `EMPTY_MAC` — мод **не опрашивает** MAC-адреса сетевых адаптеров и не отправляет HWID на внешние серверы.
   - Поддерживается дополнительная парольная защита хранилища аккаунтов (`PasswordCrypt`).
3. **Отключение телеметрии и аппаратной телеметрии Minecraft**:
   - `PrivacyPreLaunch` (`src/main/java/recovery/privacy/PrivacyPreLaunch.java`): на этапе `preLaunch` подменяет `io.netty.machineId` случайным локально администрируемым идентификатором (`02:...`) при каждом запуске клиента.
   - `TelemetryMixin` (`src/main/java/recovery/privacy/mixin/TelemetryMixin.java`): принудительно возвращает `false` из `MinecraftClient.isTelemetryEnabledByApi()` и `isOptionalTelemetryEnabled()`.
   - `GlxMixin` (`src/main/java/recovery/privacy/mixin/GlxMixin.java`): заменяет `GLX._getCpuInfo()` на `"Disabled (privacy build)"`.
   - `MetricsMixin` (`src/main/java/recovery/privacy/mixin/MetricsMixin.java`): возвращает пустой набор из `ServerSamplerSource.createSystemSamplers()`.
   - `SystemDetailsMixin` (`src/main/java/recovery/privacy/mixin/SystemDetailsMixin.java`): исключает секции `hardware`, `processor`, `graphics`, `memory`, `Memory`, `CPUs`, `JVM Flags` и `Debug Flags` из системных отчётов.

## Проверка целостности релизных сборок

Перед установкой сверяйте SHA-256 загруженного `.jar` с официальным файлом `SHA256SUMS.txt` из [GitHub Releases](https://github.com/blinoed-UWU/kimiko-privacy/releases):

```text
d6c675a0278b58e3d31009c68474ec15b3736a1986122baec82a99dedc61ad0a  kimiko-privacy-1.5-privacy.jar
```

```bash
# Linux / macOS
sha256sum kimiko-privacy-1.5-privacy.jar

# Windows (PowerShell)
Get-FileHash .\kimiko-privacy-1.5-privacy.jar -Algorithm SHA256
```

## Как сообщить об уязвимости

Если вы обнаружили проблему безопасности, обход `NetworkPolicy`, утечку учётных данных или потенциальную уязвимость в моде либо веб-сайте:

1. **Предпочтительный способ (конфиденциально)**: откройте приватный отчёт через [GitHub Security Advisories](https://github.com/blinoed-UWU/kimiko-privacy/security/advisories/new).
2. **Альтернативный способ (для некритических замечаний по приватности без эксплуатации)**: создайте Issue через форму [Bug Report](https://github.com/blinoed-UWU/kimiko-privacy/issues/new?template=bug_report.yml) с указанием подсистемы **«Приватность и сетевая политика»**.

### Что включить в отчёт

- Затрагиваемый класс, миксин или ресурс (например, путь к файлу в `src/` или `site/`).
- Пошаговое описание воспроизведения и оценка потенциального влияния.
- Версию релиза (или хэш коммита), версию Minecraft/Fabric и ОС.

> **Важно:** никогда не прикладывайте к публичным Issue токены Microsoft OAuth, refresh-токены, файлы хранилища IAS или личные пароли.

Мы рассматриваем поступившие отчёты в приоритетном порядке, подтверждаем получение и публикуем исправление с обновлением `SHA256SUMS.txt` в новом релизе.
