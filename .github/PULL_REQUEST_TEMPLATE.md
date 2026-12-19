## Описание изменений

<!-- Кратко опишите, что делает этот PR и какую задачу решает. -->

Связанный issue: `Closes #`

## Затрагиваемая область

- [ ] Визуалы / шейдеры (`Blaze3D`, `HandShaderProgram`, `ScarGlassRenderer`, `TargetCircleBloomRenderer`)
- [ ] Косметика и питомцы (`GeckoLib`, `CosmeticsPage`, `Customization`, `CustomPet`)
- [ ] Мини-игра «Подкидной Дурак» (`CardsScreen`, `CardsClient`, `CardsLocalGame`)
- [ ] Менеджер аккаунтов IAS (`MicrosoftAccount`, `HardwareCrypt`)
- [ ] Аудио / микрофон / MPRIS / голосовые заметки
- [ ] Главное меню / HUD / ClickGUI / локализация
- [ ] Приватность и сетевая политика (`recovery.privacy.*`)
- [ ] Утилиты (`rtx.kimiko.api.modules.impl.Utils.*`)
- [ ] Веб-сайт (`site/`) или CI/документация (`.github/`, `README.md`)

## Обязательный чеклист

- [ ] **Zero `@Metadata` changes**: аннотации Kotlin `@Metadata(...)` в декомпилированных классах не изменены и не удалены
- [ ] **Сборка мода проходит успешно**: проверено локально командой `./gradlew build --no-daemon` (или с `-Dorg.gradle.jvmargs="-Xmx4G -XX:+UseG1GC"`)
- [ ] **Инварианты `HANDOFF` и приватности сохранены**:
  - `recovery.privacy.NetworkPolicy` по-прежнему блокирует Discord webhooks (`/webhooks/`), userinfo в URI, нелокальные raw-сокеты и опрос сетевых интерфейсов / `*.hwid`
  - `HardwareCrypt` не опрашивает MAC-адреса (`EMPTY_MAC`)
  - `PrivacyPreLaunch`, `TelemetryMixin`, `GlxMixin`, `MetricsMixin`, `SystemDetailsMixin` активны и не ослаблены
- [ ] **Отсутствие секретов и локальных путей**: в diff нет токенов, паролей, личных IP-адресов и абсолютных путей к домашнему каталогу
- [ ] *(Если изменён `site/`)* Пройдены `cd site && npm ci && npx tsc -b && npm run build`, сохранены требования WCAG 2.2 AA и `base: './'`

## Как проверялось

<!-- Укажите выполненные команды сборки/тестов и наблюдаемый результат. -->
