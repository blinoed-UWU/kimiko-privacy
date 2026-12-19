import type { ChangelogEntry, InstallPlatform } from '../types';

export const SITE_LINKS = {
  repo: 'https://github.com/blinoed-UWU/kimiko-privacy',
  releaseTag: 'v1.5.3-privacy',
  releasePage: 'https://github.com/blinoed-UWU/kimiko-privacy/releases/tag/v1.5.3-privacy',
  downloadJar:
    'https://github.com/blinoed-UWU/kimiko-privacy/releases/download/v1.5.3-privacy/kimiko-privacy-1.5-privacy.jar',
  issues: 'https://github.com/blinoed-UWU/kimiko-privacy/issues',
  actions: 'https://github.com/blinoed-UWU/kimiko-privacy/actions',
  security: 'https://github.com/blinoed-UWU/kimiko-privacy/blob/main/SECURITY.md',
  pagesUrl: 'https://blinoed-uwu.github.io/kimiko-privacy/',
} as const;

export const BUILD_META = {
  version: '1.5-privacy',
  releaseVersion: 'v1.5.3',
  mcVersion: '1.21.11',
  jarName: 'kimiko-privacy-1.5-privacy.jar',
  jarSize: '58,8\u00A0МБ',
  sha256: 'd6c675a0278b58e3d31009c68474ec15b3736a1986122baec82a99dedc61ad0a',
} as const;

export const NAV_ITEMS = [
  { href: '#preview', label: 'Превью' },
  { href: '#modules', label: 'Модули' },
  { href: '#cosmetics', label: 'Гардероб' },
  { href: '#durak', label: 'Дурак' },
  { href: '#privacy', label: 'Приватность' },
  { href: '#install', label: 'Установка' },
  { href: '#changelog', label: 'Изменения' },
] as const;

export const FACTUAL_METRICS = [
  { value: '88', label: 'модулей', detail: '42 Visuals · 30 Utils · 16 Interface' },
  { value: '203', label: 'шейдера GLSL 150', detail: 'Blaze3D RenderPipeline и пост-эффекты' },
  { value: '140', label: 'миксинов', detail: 'включая 4 изолированных privacy-миксина' },
  { value: '0', label: 'MAC / HWID', detail: '0 телеметрии · 6 языков · 1927 ключей' },
] as const;

export const COSMETIC_SLOTS = {
  head: [
    { id: 'none', label: 'Пусто', note: 'Без головного убора' },
    { id: 'crown', label: 'Корона', note: 'Модель GeckoLib' },
    { id: 'hat', label: 'Шляпа', note: 'Классическая шляпа' },
    { id: 'halo', label: 'Нимб', note: 'Светящееся кольцо над головой' },
  ],
  wings: [
    { id: 'none', label: 'Пусто', note: 'Без крыльев' },
    { id: 'royal', label: 'Королевские', note: 'Рельефные крылья с анимацией полёта' },
    { id: 'seraph', label: 'Серафим', note: 'Многослойные перьевые крылья' },
    { id: 'feathered', label: 'Пернатые', note: 'Лёгкий силуэт для PvP' },
    { id: 'kagune', label: 'Кагуне', note: 'Динамические отростки с подсветкой' },
  ],
  shoulder: [
    { id: 'none', label: 'Пусто', note: 'Плечо свободно' },
    { id: 'goat', label: 'Коза', note: 'Мини-спутник на плече игрока' },
  ],
  pet: [
    { id: 'none', label: 'Пусто', note: 'Без питомца' },
    { id: 'frog', label: 'Лягушка', note: 'Прыгающий компаньон' },
    { id: 'robot', label: 'Робот', note: '9 сменных скинов (type_1–type_9)' },
    { id: 'owl', label: 'Сова', note: 'Парящий ночной питомец' },
    { id: 'chekushka', label: 'Чекушка', note: 'Компактная 3D-фигурка' },
    { id: 'goat', label: 'Коза', note: 'Спутник-коза рядом с игроком' },
    { id: 'nightmare_bb', label: 'Кошмарный ББ', note: 'Модель из хоррор-серии' },
    { id: 'ufo', label: 'НЛО', note: 'Тарелка с отдельным UfoGlowLayer' },
  ],
} as const;

export const ROBOT_SKINS = Array.from({ length: 9 }, (_, i) => ({
  index: i + 1,
  id: `type_${i + 1}`,
  label: `Робот #${i + 1}`,
  texture: `./assets/robot/type_${i + 1}.png`,
  file: `textures/entity/robot/type_${i + 1}.png`,
}));

export interface PrivacyAuditItem {
  id: string;
  badge: string;
  title: string;
  summary: string;
  proofLabel: string;
  proofValue: string;
  details: string[];
}

export const PRIVACY_AUDIT_ITEMS: PrivacyAuditItem[] = [
  {
    id: 'network-policy',
    badge: 'recovery.privacy.NetworkPolicy',
    title: 'Блокировка вебхуков и контроль соединений',
    summary:
      'Единая сетевая политика перехватывает исходящие HTTP/WebSocket-запросы, обрывает любые URL с /webhooks/ без учёта регистра и запрещает нелокальные raw-сокеты.',
    proofLabel: 'Политика сокетов',
    proofValue: '0 телеметрических сокетов · redirect-safe HTTP',
    details: [
      'Регистронезависимая фильтрация пути /webhooks/ и /webhooks — перекрывает канал утечек Discord-вебхуков.',
      'Соблюдает политику 3xx-редиректов для радиопотоков и лирики без поломки легитимных модулей.',
      'Блокирует URI с rawUserInfo и запрещает перебор системных сетевых интерфейсов (noInterfaces -> Stream.empty()).',
    ],
  },
  {
    id: 'hardware-crypt',
    badge: 'ias.crypt.HardwareCrypt',
    title: 'Локальное шифрование без MAC и HWID',
    summary:
      'Менеджер аккаунтов шифрует сохранённые сессии PBKDF2 + AES со случайной 128-байтовой солью, но ключ выводится локально через SHA-256 без обращения к MAC-адресам.',
    proofLabel: 'Проверка байткода (javap)',
    proofValue: 'EMPTY_MAC = byte[0] · 0 вызовов NetworkInterface',
    details: [
      'Использует константу EMPTY_MAC вместо чтения аппаратных адресов сетевых карт.',
      'Свойства *.hwid принудительно возвращают пустую строку через NetworkPolicy.profileSetting().',
      'Неблокирующая асинхронная цепочка IAS: Microsoft OAuth -> XBL -> XSTS -> MCA/MCP + мгновенный оффлайн-вход.',
    ],
  },
  {
    id: 'privacy-mixins',
    badge: 'PrivacyPreLaunch + 4 миксина',
    title: 'Изоляция телеметрии Minecraft ещё до запуска',
    summary:
      'Точка входа preLaunch подменяет io.netty.machineId случайным локальным идентификатором, а четыре миксина глушат встроенный сбор телеметрии и системного профиля игры.',
    proofLabel: 'kimiko.privacy.mixins.json',
    proofValue: 'TelemetryMixin · SystemDetailsMixin · MetricsMixin · GlxMixin',
    details: [
      'PrivacyPreLaunch запускается до инициализации Minecraft и Netty, исключая привязку по machineId.',
      'TelemetryMixin и MetricsMixin отключают отправку событий телеметрии и сбор профильных метрик.',
      'SystemDetailsMixin и GlxMixin не дают утекать детальной аппаратной сводке.',
    ],
  },
  {
    id: 'linux-audio',
    badge: 'PulseVocalEngine + MprisMediaSession',
    title: 'Чистая Java-аудиоархитектура на Linux',
    summary:
      'Вместо нативных бинарных DLL клиент использует прозрачный Java-код: захват монитора PulseAudio/PipeWire для вокального FFT и D-Bus/MPRIS для плееров.',
    proofLabel: 'Спектральный анализ',
    proofValue: 'FFT 1024 · 22050 Гц · вокальная полоса 250–4000 Гц',
    details: [
      'PulseVocalEngine читает системный монитор через parec (PCM s16le mono) и считает долю энергии вокала каждые ~46 мс.',
      'MprisMediaSession работает через playerctl или прямой dbus-send со Spotify, VLC, mpv и браузерами.',
      'На Windows остаётся совместимость с системным SMTC, а на Linux модуль LyricsText и MediaPlayer работают из коробки.',
    ],
  },
];

export const DEPENDENCIES = [
  {
    name: 'Minecraft',
    requirement: '1.21.11',
    note: 'Целевая версия рендера Blaze3D / RenderPipeline',
    required: true,
  },
  {
    name: 'Fabric Loader',
    requirement: '>= 0.19.3',
    note: 'Указано в fabric.mod.json (depends.fabricloader)',
    required: true,
  },
  {
    name: 'Java Runtime',
    requirement: '>= 21',
    note: 'Рекомендуется Eclipse Temurin 21 LTS',
    required: true,
  },
  {
    name: 'Fabric API',
    requirement: 'под 1.21.11',
    note: 'Базовые события и клиентские хуки Fabric',
    required: true,
  },
  {
    name: 'Fabric Language Kotlin',
    requirement: 'под 1.21.11',
    note: 'Среда выполнения для модулей на Kotlin',
    required: true,
  },
] as const;

export const BUNDLED_JARS = [
  'GeckoLib 5.4.5 (1.21.11)',
  'Concentus 1.0.1 (Opus)',
  'opus4j 2.1.3',
  'rnnoise4j 2.1.3',
  'speex4j 1.0.3',
  'JNA 5.15.0',
  'JLayer 1.0.1 + JAAD 0.9.4',
  'NightConfig Core & TOML 3.8.3',
] as const;

export const INSTALL_PLATFORMS: Record<
  InstallPlatform,
  {
    label: string;
    pathHint: string;
    steps: string[];
    commandLabel: string;
    command: string;
  }
> = {
  launcher: {
    label: 'FreesmLauncher / Prism',
    pathHint: 'Экземпляр -> Редактировать -> Моды -> Добавить файл',
    steps: [
      'Создайте инстанс Minecraft 1.21.11 с загрузчиком Fabric версии 0.19.3 или выше и Java 21.',
      'Установите из встроенного каталога Modrinth два обязательных мода: Fabric API и Fabric Language Kotlin.',
      'Скачайте kimiko-privacy-1.5-privacy.jar со страницы релиза v1.5.3-privacy и добавьте файл в список модов экземпляра.',
      'Запустите игру — при первом входе откроется обновлённое главное меню Kimiko с разблокированным гардеробом.',
    ],
    commandLabel: 'Проверка контрольной суммы перед установкой',
    command: `echo "${BUILD_META.sha256}  ${BUILD_META.jarName}" | sha256sum -c -`,
  },
  linux: {
    label: 'Linux',
    pathHint: '~/.minecraft/mods/',
    steps: [
      'Убедитесь, что установлен Fabric Loader >= 0.19.3 для 1.21.11, а в папке mods уже лежат Fabric API и Fabric Language Kotlin.',
      'Скачайте JAR релиза v1.5.3-privacy и проверьте его SHA-256 через sha256sum.',
      'Для работы LyricsText и MediaPlayer на Linux убедитесь, что доступен playerctl (или dbus-send) и parec (PipeWire/PulseAudio).',
      'Переместите JAR в каталог ~/.minecraft/mods/ и запустите профиль Fabric 1.21.11.',
    ],
    commandLabel: 'Команды для терминала Linux (bash)',
    command: `curl -fLO "${SITE_LINKS.downloadJar}"
echo "${BUILD_META.sha256}  ${BUILD_META.jarName}" | sha256sum -c -
mkdir -p ~/.minecraft/mods && cp "${BUILD_META.jarName}" ~/.minecraft/mods/`,
  },
  windows: {
    label: 'Windows',
    pathHint: '%APPDATA%\\.minecraft\\mods\\',
    steps: [
      'Установите Fabric Loader >= 0.19.3 на Minecraft 1.21.11 (Java 21+) и положите Fabric API + Fabric Language Kotlin в папку mods.',
      'Скачайте kimiko-privacy-1.5-privacy.jar кнопкой выше и сверьте хеш в PowerShell.',
      'Скопируйте файл в %APPDATA%\\.minecraft\\mods\\ и откройте игру через лаунчер.',
      'Открытие ClickGUI по умолчанию — клавиша Right Shift (настраивается внутри модуля Click GUI).',
    ],
    commandLabel: 'Проверка SHA-256 и копирование (PowerShell)',
    command: `Get-FileHash .\\${BUILD_META.jarName} -Algorithm SHA256
# Ожидается: ${BUILD_META.sha256.toUpperCase()}
Copy-Item .\\${BUILD_META.jarName} "$env:APPDATA\\.minecraft\\mods\\"`,
  },
  macos: {
    label: 'macOS',
    pathHint: '~/Library/Application Support/minecraft/mods/',
    steps: [
      'Установите Fabric Loader >= 0.19.3 для Minecraft 1.21.11 с JDK 21 (Apple Silicon или Intel).',
      'Поместите совместимые версии Fabric API и Fabric Language Kotlin в каталог модов.',
      'Проверьте контрольную сумму скачанного файла через shasum -a 256 и перенесите JAR в папку mods.',
      'Запустите профиль Fabric — GeckoLib и аудиокодеки уже встроены в JAR и не требуют отдельной загрузки.',
    ],
    commandLabel: 'Команды для терминала macOS (zsh)',
    command: `curl -fLO "${SITE_LINKS.downloadJar}"
echo "${BUILD_META.sha256}  ${BUILD_META.jarName}" | shasum -a 256 -c -
mkdir -p "$HOME/Library/Application Support/minecraft/mods"
cp "${BUILD_META.jarName}" "$HOME/Library/Application Support/minecraft/mods/"`,
  },
};

export const REMAKE_CHANGELOG: ChangelogEntry[] = [
  {
    version: 'Remake 1.5.3',
    date: '17.12.2026',
    title: 'Завершение всех подсистем и аудит 410 исходных файлов',
    summary:
      'Полноценный игровой стол «Подкидного Дурака», вход в Microsoft-аккаунты IAS, голосовые заметки и микрофон, пост-шейдеры рук/осколков/свечения, точная баллистика Trow Pearl Helper, 9 скинов робота и двусторонняя синхронизация гардероба.',
    highlights: [
      'Точный дискретный солвер баллистики жемчуга под физику MC 1.21.11 (applyGravity -> applyDrag -> move)',
      'Dual Kawase Bloom для TargetCircle, компилятор HandShaderProgram и эффект расколотого стекла ScarGlass',
      'Аудит и стабилизация 410 файлов кодовой базы, чистый PulseVocalEngine (FFT) и MprisMediaSession на Linux',
    ],
  },
  {
    version: 'Remake 1.5.2',
    date: '30.10.2026',
    title: 'Стабильность рендера, ножницы Scissor и потокобезопасность',
    summary:
      'Глобальная чистка багов: устранён срыв ножниц Scissor (элементы больше не выходят за границы панелей), защищены кнопки главного меню, обеспечена потокобезопасность списков друзей и конфигов.',
    highlights: [
      'Исправлены RoundedScissor и стек клиппинга в прокручиваемых списках меню',
      'Потокобезопасное сохранение профилей, конфигов и обработка входа в аккаунты',
    ],
  },
  {
    version: 'Главное меню',
    date: '28.10.2026',
    title: 'Анимированный экран, живые обои и быстрые панели',
    summary:
      'Интерактивное стеклянное меню Kimiko стало основным экраном клиента: добавлены плавные интро-переходы, выбор живых обоев, встроенная лента новостей и безопасный возврат в ванильное меню.',
    highlights: [
      'Единая система стилей MenuTheme с адаптивным масштабированием под разрешение окна',
      'Волна тем ThemeWave и мгновенный предпросмотр фонов',
    ],
  },
  {
    version: 'Косметика',
    date: '25.10.2026',
    title: 'Полная локальная разблокировка гардероба и питомцев',
    summary:
      'Все 14 косметических позиций — головные уборы, 4 типа крыльев, коза на плече и 7 питомцев (включая 9 скинов робота) — разблокированы локально без привязки к донатам и внешним сайтам.',
    highlights: [
      'Двусторонняя синхронизация между страницей «Гардероб» и модулями Customization / Custom Pet',
      'Автономный рендер моделей через встроенный GeckoLib 5.4.5',
    ],
  },
  {
    version: 'IAS Аккаунты',
    date: '20.10.2026',
    title: 'Переключение аккаунтов без перезапуска игры',
    summary:
      'Встроен менеджер учётных записей IAS: быстрое переключение между Microsoft- и оффлайн-профилями прямо из клиента, автообновление refresh-токена и подгрузка скинов.',
    highlights: [
      'Асинхронная цепочка OAuth / XBL / XSTS / MCA / MCP без подвисания главного потока',
      'Локальное шифрование HardwareCrypt с опциональной парольной защитой',
    ],
  },
  {
    version: 'Безопасность',
    date: '16.10.2026',
    title: 'Автономный режим, NetworkPolicy и отключение телеметрии',
    summary:
      'Вырезаны внешние каналы сбора данных: добавлен PrivacyPreLaunch, 4 миксина изоляции телеметрии, блокировка Discord-вебхуков и полный отказ от сбора MAC/HWID.',
    highlights: [
      '0 вызовов NetworkInterface в HardwareCrypt и подмена io.netty.machineId до старта игры',
      'Прозрачный открытый исходный код и воспроизводимая сборка через ./gradlew build',
    ],
  },
];
