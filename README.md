# Kimiko Privacy 1.5-privacy (Minecraft 1.21.11 Fabric)

**Recode by ShadowTLS** — автономный, приватный и полностью переработанный клиентский Fabric-мод для Minecraft `1.21.11` (Fabric Loader, Java 21, GeckoLib, Blaze3D/RenderPipeline).

## Ключевые подсистемы

- **Визуалы и пост-обработка (Blaze3D)**:
  - Полноценный компилятор и превью пользовательских шейдеров рук (`HandShaderProgram`), эффект расколотого стекла (`ScarGlassRenderer`), двухпроходный Dual Kawase Bloom для целевых кругов (`TargetCircleBloomRenderer`), а также `GlassVapor`, `FogBlur`, `CustomSky`, `ShaderHands`, `ProjectileHelper`, `TargetESP`, `ModelCollapse`, `PortalLive`.
- **Главное меню, HUD и виджеты**:
  - Собственное анимированное главное меню с живыми обоями, историей новостей ремейка, локальным гардеробом косметики, перетаскиваемым HUD (`DragManager`), MPRIS/PulseAudio медиаплеером и локализацией (`I18n`).
- **Косметика и питомцы (GeckoLib)**:
  - Все головные уборы, 4 типа крыльев, коза на плече и 7 питомцев (включая все 9 скинов робота `type_1`..`type_9`) разблокированы локально с двусторонней синхронизацией между страницей гардероба и ClickGUI.
- **Менеджер аккаунтов (IAS)**:
  - Переключение между оффлайн- и Microsoft-аккаунтами без перезапуска игры (`MicrosoftAccount` OAuth/XBL/XSTS/MCA/MCP цепочка с автообновлением refresh-токена), локальное детерминированное шифрование (`HardwareCrypt` без сбора MAC-адресов) и парольная защита.
- **Голосовые функции и социалка**:
  - Захват микрофона (`MicCapture`), запись и отправка Opus-голосовых заметок (`VoiceNoteRecorder`), голосовой чат пати (`PartyVoice`, `PartyClient`), внутриигровой мессенджер (`MessengerClient`), система присутствия (`ClientPresence`) с неблокирующим экспоненциальным backoff и безопасной очисткой ресурсов при выходе.
- **Мини-игра «Подкидной Дурак»**:
  - Полноценный игровой стол (`CardsScreen`) с лобби, игрой против бота и онлайн-соперников, веером карт из атласа, козырем, 6 слотами боя, переводом (ПКМ), эмоциями и таймером хода.
- **Утилиты**:
  - `TrowPearlHelper` с точной баллистикой эндер-жемчуга (учёт сопротивления воздуха и гравитации), `ClickPearl`, `FuntimeHelper`, `HolyWorldHelper`, `InventoryTemplates`, `AutoResell`, `AutoDuel`, `StreamerMode` и др.

## Требования

- Java 21+
- Gradle (wrapper `./gradlew` включён в репозиторий)

## Сборка

```bash
./gradlew build --no-daemon
```

Готовый мод собирается в `build/libs/kimiko-privacy-1.5-privacy.jar`.
