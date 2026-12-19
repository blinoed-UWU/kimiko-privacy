# Kimiko Privacy 1.5-privacy (Minecraft 1.21.11 Fabric)

[![Minecraft 1.21.11](https://img.shields.io/badge/Minecraft-1.21.11-62B47A?style=flat-square)](https://www.minecraft.net/)
[![Fabric Loader >=0.19.3](https://img.shields.io/badge/Fabric_Loader-%3E%3D0.19.3-DBD0B4?style=flat-square)](https://fabricmc.net/)
[![Java 21+](https://img.shields.io/badge/Java-21%2B-ED8B00?style=flat-square)](https://adoptium.net/)
[![Build Fabric Mod](https://github.com/blinoed-UWU/kimiko-privacy/actions/workflows/build.yml/badge.svg)](https://github.com/blinoed-UWU/kimiko-privacy/actions/workflows/build.yml)
[![Deploy Website](https://github.com/blinoed-UWU/kimiko-privacy/actions/workflows/pages.yml/badge.svg)](https://github.com/blinoed-UWU/kimiko-privacy/actions/workflows/pages.yml)
[![Latest Release](https://img.shields.io/github/v/release/blinoed-UWU/kimiko-privacy?style=flat-square)](https://github.com/blinoed-UWU/kimiko-privacy/releases/latest)

**Recode by ShadowTLS** — автономный, приватный и полностью переработанный визуально-утилитарный клиентский Fabric-мод для Minecraft `1.21.11` (Fabric Loader, Java 21, GeckoLib 5.4.5, Blaze3D / RenderPipeline).

### Быстрые ссылки

- **Официальный сайт (Live Website):** https://blinoed-uwu.github.io/kimiko-privacy/
- **Прямая загрузка (`v1.5.3-privacy` JAR):** https://github.com/blinoed-UWU/kimiko-privacy/releases/download/v1.5.3-privacy/kimiko-privacy-1.5-privacy.jar
- **Все релизы и `SHA256SUMS.txt`:** https://github.com/blinoed-UWU/kimiko-privacy/releases
- **История изменений:** [CHANGELOG.md](CHANGELOG.md) · **Политика приватности и безопасности:** [SECURITY.md](SECURITY.md)

### Проверенная контрольная сумма (`v1.5.3-privacy`)

```text
d6c675a0278b58e3d31009c68474ec15b3736a1986122baec82a99dedc61ad0a  kimiko-privacy-1.5-privacy.jar
```

```bash
# Linux / macOS
sha256sum kimiko-privacy-1.5-privacy.jar

# Windows (PowerShell)
Get-FileHash .\kimiko-privacy-1.5-privacy.jar -Algorithm SHA256
```

---

## Ключевые подсистемы (88 модулей)

Мод включает **88 встроенных модулей** (**42 Visuals**, **30 Utils**, **16 Interface**) и **8 фирменных цветовых палитр `ThemeWave`**:

- **Визуалы и пост-обработка (Blaze3D)**:
  - Компилятор и превью пользовательских шейдеров рук (`HandShaderProgram`), эффект расколотого стекла (`ScarGlassRenderer`), двухпроходный Dual Kawase Bloom для целевых кругов (`TargetCircleBloomRenderer`), а также `GlassVapor`, `FogBlur`, `Ambience`, `ShaderHands`, `ProjectileHelper`, `TargetESP`, `ModelCollapse`, `PortalLive`, `CustomSwords`, `Trails`, `WaveyCapes`.
- **Главное меню, HUD и виджеты**:
  - Собственное анимированное главное меню с живыми обоями, лентой новостей ремейка (`NewsPage`), локальным гардеробом косметики (`CosmeticsPage`), перетаскиваемым HUD (`DragManager`), медиаплеером (MPRIS / PulseAudio), поддержкой локализаций (`I18n`: `ru`, `en`, `uk`, `de`, `pl`) и 8 палитрами `ThemeWave`.
- **Косметика и питомцы (GeckoLib)**:
  - Все головные уборы, 4 типа крыльев, коза на плече, плащи и 7 питомцев (включая все 9 скинов робота `type_1`..`type_9`) разблокированы локально с двусторонней синхронизацией между страницей гардероба и ClickGUI.
- **Менеджер аккаунтов (IAS)**:
  - Переключение между оффлайн- и Microsoft-аккаунтами без перезапуска игры (`MicrosoftAccount` OAuth → XBL → XSTS → MCA → MCP с автообновлением refresh-токена), локальное детерминированное шифрование (`HardwareCrypt` без сбора MAC-адресов) и парольная защита.
- **Голосовые функции и социалка**:
  - Захват микрофона (`MicCapture`), запись и отправка Opus-голосовых заметок (`VoiceNoteRecorder`), голосовой чат пати (`PartyVoice`, `PartyClient`), шумоподавление RNNoise/AGC, внутриигровой мессенджер (`MessengerClient`), система присутствия (`ClientPresence`) с неблокирующим экспоненциальным backoff и корректным освобождением ресурсов при выходе.
- **Мини-игра «Подкидной Дурак»**:
  - Полноценный игровой стол (`CardsScreen`) с лобби, игрой против бота и онлайн-соперников, веером карт из атласа `2048×1024`, козырем, 6 слотами боя, переводом (ПКМ), эмоциями и таймером хода.
- **Утилиты**:
  - `TrowPearlHelper` с точной баллистикой эндер-жемчуга (учёт сопротивления воздуха и гравитации), `ClickPearl`, `FuntimeHelper`, `HolyWorldHelper`, `ShulkerPreview`, `AutoResell`, `AutoDuel`, `StreamerMode`, `Optimization` и др.
- **Приватность и сетевая изоляция**:
  - `NetworkPolicy` (блокировка Discord webhooks, userinfo и нелокальных raw-сокетов), `PrivacyPreLaunch` (рандомизация `io.netty.machineId`), `TelemetryMixin`, `GlxMixin`, `MetricsMixin`, `SystemDetailsMixin`. Подробнее — в [SECURITY.md](SECURITY.md).

---

## Установка

### Требования

| Компонент | Версия |
| --- | --- |
| Minecraft | `1.21.11` |
| Fabric Loader | `>=0.19.3` (рекомендуется `0.19.5`) |
| Fabric API | совместимая версия под `1.21.11` (проверено на `0.141.6+1.21.11`) |
| Fabric Language Kotlin | совместимая версия (проверено на `1.13.12+kotlin.2.4.0`) |
| Java | `21` или новее (Eclipse Temurin / OpenJDK 21+) |

> GeckoLib (`5.4.5`) и нативные аудиокодеки (Opus, RNNoise, Speex, JNA) уже встроены в `.jar` через Jar-in-Jar — устанавливать их отдельно не нужно.

### Шаги установки

1. Установите **Fabric Loader `>=0.19.3`** для **Minecraft `1.21.11`** (в официальном лаунчере, Prism Launcher или Modrinth App).
2. Поместите **Fabric API** и **Fabric Language Kotlin** в папку `mods/` вашего профиля Minecraft.
3. Скачайте [`kimiko-privacy-1.5-privacy.jar`](https://github.com/blinoed-UWU/kimiko-privacy/releases/download/v1.5.3-privacy/kimiko-privacy-1.5-privacy.jar) из релиза `v1.5.3-privacy`, сверьте SHA-256 и скопируйте файл в `mods/`:
   - **Linux:** `~/.minecraft/mods/`
   - **Windows:** `%APPDATA%\.minecraft\mods\`
   - **macOS:** `~/Library/Application Support/minecraft/mods/`
4. Запустите профиль с Java 21+.

---

## Локальная сборка

### Сборка Fabric-мода (Gradle 9.7 / Loom 1.18.2)

Для запуска сборки Gradle + Fabric Loom `1.18.2` требуется **JDK 25+** (`JAVA_HOME`), а компиляция байткода мода выполняется через Gradle Toolchain под **Java 21**. Gradle wrapper (`./gradlew`) уже включён в репозиторий:

```bash
./gradlew build --no-daemon
```

На системах с ограниченной ОЗУ (≤ 8 ГБ, включая GitHub Actions runners) можно ограничить кучу Gradle до 4 ГБ:

```bash
./gradlew build --no-daemon -Dorg.gradle.jvmargs="-Xmx4G -XX:+UseG1GC"
```

Готовый артефакт собирается в `build/libs/kimiko-privacy-1.5-privacy.jar`.

### Сборка официального веб-сайта (`site/`, Node.js 22+)

Исходный код витрины находится в каталоге `site/` (Vite 6 + React 19 + TypeScript + Tailwind CSS v4):

```bash
cd site
npm ci
npx tsc -b
npm run build
```

Статический бандл формируется в `site/dist/` с относительными путями (`base: './'`) и автоматически публикуется на GitHub Pages через `.github/workflows/pages.yml`.

---

## Содействие и обратная связь

- Нашли баг или краш? Создайте [Bug Report](https://github.com/blinoed-UWU/kimiko-privacy/issues/new?template=bug_report.yml).
- Есть идея для улучшения? Откройте [Feature Request](https://github.com/blinoed-UWU/kimiko-privacy/issues/new?template=feature_request.yml).
- Перед отправкой Pull Request сверьтесь с чеклистом в [.github/PULL_REQUEST_TEMPLATE.md](.github/PULL_REQUEST_TEMPLATE.md) (в частности, **запрещено изменять или удалять Kotlin `@Metadata` аннотации**).
