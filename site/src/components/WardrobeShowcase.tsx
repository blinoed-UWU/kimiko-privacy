import { useRef, useState } from 'react';
import { Bot, Crown, Feather, RefreshCw, RotateCcw, ShieldCheck, Sparkles } from 'lucide-react';
import { COSMETIC_SLOTS, ROBOT_SKINS } from '../data/siteContent';

interface WardrobeShowcaseProps {
  onNotify: (text: string) => void;
}

type HeadId = (typeof COSMETIC_SLOTS.head)[number]['id'];
type WingsId = (typeof COSMETIC_SLOTS.wings)[number]['id'];
type ShoulderId = (typeof COSMETIC_SLOTS.shoulder)[number]['id'];
type PetId = (typeof COSMETIC_SLOTS.pet)[number]['id'];

export function WardrobeShowcase({ onNotify }: WardrobeShowcaseProps) {
  const [head, setHead] = useState<HeadId>('crown');
  const [wings, setWings] = useState<WingsId>('seraph');
  const [shoulder, setShoulder] = useState<ShoulderId>('goat');
  const [pet, setPet] = useState<PetId>('robot');
  const [robotSkin, setRobotSkin] = useState<number>(1); // 1..9
  const radioRefs = useRef<(HTMLButtonElement | null)[]>([]);

  const headItem = COSMETIC_SLOTS.head.find((i) => i.id === head) ?? COSMETIC_SLOTS.head[0];
  const wingsItem = COSMETIC_SLOTS.wings.find((i) => i.id === wings) ?? COSMETIC_SLOTS.wings[0];
  const shoulderItem =
    COSMETIC_SLOTS.shoulder.find((i) => i.id === shoulder) ?? COSMETIC_SLOTS.shoulder[0];
  const petItem = COSMETIC_SLOTS.pet.find((i) => i.id === pet) ?? COSMETIC_SLOTS.pet[0];

  const activeRobot = ROBOT_SKINS[robotSkin - 1] ?? ROBOT_SKINS[0];

  const cycleValue = <T extends string>(list: readonly { id: T }[], current: T): T => {
    const idx = list.findIndex((item) => item.id === current);
    return list[(idx + 1) % list.length].id;
  };

  const randomizeSet = () => {
    const pick = <T,>(arr: readonly T[]): T => arr[Math.floor(Math.random() * arr.length)];
    const nonEmptyHeads = COSMETIC_SLOTS.head.filter((x) => x.id !== 'none');
    const nonEmptyWings = COSMETIC_SLOTS.wings.filter((x) => x.id !== 'none');
    const nonEmptyPets = COSMETIC_SLOTS.pet.filter((x) => x.id !== 'none');

    const nextHead = pick(nonEmptyHeads).id;
    const nextWings = pick(nonEmptyWings).id;
    const nextShoulder = Math.random() > 0.35 ? 'goat' : 'none';
    const nextPet = pick(nonEmptyPets).id;
    const nextRobot = Math.floor(Math.random() * 9) + 1;

    setHead(nextHead);
    setWings(nextWings);
    setShoulder(nextShoulder);
    setPet(nextPet);
    setRobotSkin(nextRobot);
    onNotify('Собран случайный сет косметики');
  };

  const resetSet = () => {
    setHead('none');
    setWings('none');
    setShoulder('none');
    setPet('none');
    onNotify('Все слоты гардероба очищены');
  };

  const handlePickRobotSkin = (index: number) => {
    setRobotSkin(index);
    setPet('robot');
  };

  const slots = [
    {
      key: 'head',
      title: 'Голова',
      value: headItem.label,
      note: headItem.note,
      filled: head !== 'none',
      icon: Crown,
      options: COSMETIC_SLOTS.head,
      selectedId: head,
      onCycle: () => setHead((v) => cycleValue(COSMETIC_SLOTS.head, v)),
      onSelect: (id: string) => setHead(id as HeadId),
    },
    {
      key: 'wings',
      title: 'Крылья',
      value: wingsItem.label,
      note: wingsItem.note,
      filled: wings !== 'none',
      icon: Feather,
      options: COSMETIC_SLOTS.wings,
      selectedId: wings,
      onCycle: () => setWings((v) => cycleValue(COSMETIC_SLOTS.wings, v)),
      onSelect: (id: string) => setWings(id as WingsId),
    },
    {
      key: 'shoulder',
      title: 'Плечо',
      value: shoulderItem.label,
      note: shoulderItem.note,
      filled: shoulder !== 'none',
      icon: Sparkles,
      options: COSMETIC_SLOTS.shoulder,
      selectedId: shoulder,
      onCycle: () => setShoulder((v) => cycleValue(COSMETIC_SLOTS.shoulder, v)),
      onSelect: (id: string) => setShoulder(id as ShoulderId),
    },
    {
      key: 'pet',
      title: 'Питомец',
      value: pet === 'robot' ? `Робот #${robotSkin}` : petItem.label,
      note: pet === 'robot' ? `Текстура ${activeRobot.id}.png · 64×64` : petItem.note,
      filled: pet !== 'none',
      icon: Bot,
      options: COSMETIC_SLOTS.pet,
      selectedId: pet,
      onCycle: () => setPet((v) => cycleValue(COSMETIC_SLOTS.pet, v)),
      onSelect: (id: string) => setPet(id as PetId),
    },
  ];

  return (
    <section
      id="cosmetics"
      aria-labelledby="cosmetics-heading"
      className="mx-auto max-w-7xl border-t border-white/8 px-4 py-16 sm:px-6 sm:py-20 lg:px-8"
    >
      <div className="flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
        <div>
          <h2 id="cosmetics-heading" className="font-display text-2xl font-bold text-[#EFEFF7] sm:text-3xl">
            Гардероб и 9 скинов робота
          </h2>
          <p className="mt-2 max-w-2xl text-sm leading-relaxed text-[#B8B9CC]">
            Повторяет игровой экран <code translate="no" className="font-mono text-xs text-[#EFEFF7]">CosmeticsPage.java</code>:
            все 14 косметических элементов и 9 скинов робота разблокированы локально без донатов и
            внешних серверов.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={randomizeSet}
            className="kimiko-cta inline-flex min-h-10 items-center gap-2 rounded-xl px-4 py-2 text-xs font-semibold"
          >
            <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Случайный сет</span>
          </button>
          <button
            type="button"
            onClick={resetSet}
            className="inline-flex min-h-10 items-center gap-1.5 rounded-xl border border-white/12 bg-[#171A28] px-3.5 py-2 text-xs font-medium text-[#B8B9CC] transition-colors hover:border-white/22 hover:text-[#EFEFF7]"
          >
            <RotateCcw className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Сбросить</span>
          </button>
        </div>
      </div>

      {/* 4 Interactive Wardrobe Slots mirroring CosmeticsPage.java */}
      <div className="mt-7 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        {slots.map((slot) => {
          const Icon = slot.icon;
          return (
            <div
              key={slot.key}
              className={`kimiko-panel flex flex-col justify-between rounded-2xl p-4 transition-colors ${
                slot.filled ? 'kimiko-accent-border' : ''
              }`}
            >
              <div>
                <button
                  type="button"
                  onClick={slot.onCycle}
                  aria-label={`Слот ${slot.title}: ${slot.value}. Нажмите, чтобы переключить`}
                  className="group flex w-full flex-col items-center rounded-xl border border-white/8 bg-[#0E101A]/90 px-3 py-5 text-center transition-colors hover:border-white/20"
                >
                  <span
                    className="flex h-14 w-14 items-center justify-center rounded-full border transition-transform duration-150 group-hover:scale-105"
                    style={
                      slot.filled
                        ? {
                            borderColor: 'var(--accent)',
                            backgroundColor: 'color-mix(in srgb, var(--accent) 16%, #0D0F18)',
                            color: 'var(--accent-text)',
                            boxShadow:
                              '0 0 24px -6px color-mix(in srgb, var(--accent) 55%, transparent)',
                          }
                        : {
                            borderColor: 'rgba(255,255,255,0.12)',
                            backgroundColor: '#11131E',
                            color: '#8E90A8',
                          }
                    }
                  >
                    <Icon className="h-6 w-6" aria-hidden="true" />
                  </span>
                  <span className="mt-3.5 text-xs font-medium text-[#8E90A8]">{slot.title}</span>
                  <span className="mt-1 font-display text-base font-semibold text-[#EFEFF7]">
                    {slot.value}
                  </span>
                  <span className="mt-1 text-[11px] text-[#8E90A8]">{slot.note}</span>
                </button>

                {/* Direct selectable pills */}
                <div className="mt-3 flex flex-wrap gap-1.5">
                  {slot.options.map((opt) => {
                    const selected = slot.selectedId === opt.id;
                    return (
                      <button
                        key={opt.id}
                        type="button"
                        aria-pressed={selected}
                        onClick={() => slot.onSelect(opt.id)}
                        className={`min-h-7 rounded-lg border px-2 py-1 text-[11px] font-medium transition-colors ${
                          selected
                            ? 'kimiko-accent-border kimiko-accent-tint text-[#EFEFF7]'
                            : 'border-white/6 bg-[#171A28] text-[#B8B9CC] hover:border-white/16 hover:text-[#EFEFF7]'
                        }`}
                      >
                        {opt.label}
                      </button>
                    );
                  })}
                </div>
              </div>
            </div>
          );
        })}
      </div>

      {/* Two-way ClickGUI Sync Bar + 9 Authentic Robot Skins Gallery */}
      <div className="kimiko-panel mt-5 grid grid-cols-1 gap-6 rounded-2xl p-4 sm:p-5 lg:grid-cols-12 lg:items-center">
        {/* Left: Selected Robot Preview + Two-way Sync Explanation */}
        <div className="flex min-w-0 flex-col gap-4 lg:col-span-5">
          <div className="flex items-center gap-4">
            <div
              className="relative flex h-28 w-28 shrink-0 items-center justify-center overflow-hidden rounded-2xl border p-2"
              style={{
                borderColor: 'color-mix(in srgb, var(--accent) 45%, rgba(255,255,255,0.1))',
                background:
                  'radial-gradient(circle at 50% 35%, color-mix(in srgb, var(--accent) 22%, #171A28), #0D0F18)',
              }}
            >
              <img
                src={activeRobot.texture}
                alt={`Текстура питомца ${activeRobot.label} (64 на 64 пикселя)`}
                width={96}
                height={96}
                className="pixelated h-24 w-24 object-contain"
              />
            </div>

            <div className="min-w-0">
              <div className="flex items-center gap-2">
                <span
                  className="rounded-md px-2 py-0.5 font-mono text-[11px] font-semibold"
                  style={{
                    backgroundColor: 'color-mix(in srgb, var(--accent) 18%, #11131E)',
                    color: 'var(--accent-text)',
                  }}
                >
                  GeckoLib · 64×64
                </span>
                <span className="font-mono text-xs text-[#8E90A8] tabular-nums">
                  {robotSkin} / 9
                </span>
              </div>
              <h3 className="mt-1.5 font-display text-lg font-bold text-[#EFEFF7]">
                {activeRobot.label}
              </h3>
              <code translate="no" className="mt-0.5 block truncate font-mono text-[11px] text-[#8E90A8]">
                {activeRobot.file}
              </code>
              <p className="mt-2 text-xs text-[#B8B9CC]" aria-live="polite">
                Текущий сет: {headItem.label} · {wingsItem.label} · {shoulderItem.label} ·{' '}
                {pet === 'robot' ? `Робот #${robotSkin}` : petItem.label}
              </p>
            </div>
          </div>

          <div className="rounded-xl border border-white/8 bg-[#0E1019] p-3.5 text-xs leading-relaxed text-[#B8B9CC]">
            <div className="flex items-center gap-2 font-semibold text-[#EFEFF7]">
              <ShieldCheck
                className="h-4 w-4 shrink-0"
                style={{ color: 'var(--accent-text)' }}
                aria-hidden="true"
              />
              <span>Двусторонняя синхронизация с ClickGUI</span>
            </div>
            <p className="mt-1.5 text-[#B8B9CC]">
              Выбор любого слота в <code translate="no" className="font-mono text-[#EFEFF7]">CosmeticsPage</code>{' '}
              автоматически включает модули <code translate="no" className="font-mono text-[#EFEFF7]">Customization</code> и{' '}
              <code translate="no" className="font-mono text-[#EFEFF7]">Custom Pet</code> через{' '}
              <code translate="no" className="font-mono text-[#EFEFF7]">CosmeticSiteState</code>, а ПКМ по
              слоту питомца листает скины робота с 1 по 9 прямо в главном меню.
            </p>
          </div>
        </div>

        {/* Right: 9 Authentic Pixelated Robot Textures Grid */}
        <div className="min-w-0 lg:col-span-7">
          <div className="mb-3 flex items-center justify-between">
            <span className="text-xs font-semibold text-[#EFEFF7]">
              Все 9 текстур робота из ресурсов мода
            </span>
            <span translate="no" className="font-mono text-[11px] text-[#8E90A8]">
              assets/robot/type_1..9.png
            </span>
          </div>

          <div
            role="radiogroup"
            aria-label="Выбор скина питомца Робот"
            className="grid grid-cols-3 gap-2.5 sm:grid-cols-5 lg:grid-cols-3 xl:grid-cols-5"
          >
            {ROBOT_SKINS.map((skin, idx) => {
              const selected = pet === 'robot' && robotSkin === skin.index;
              const isTabStop = pet === 'robot' ? selected : idx === 0;
              return (
                <button
                  key={skin.id}
                  ref={(el) => {
                    radioRefs.current[idx] = el;
                  }}
                  type="button"
                  role="radio"
                  aria-checked={selected}
                  tabIndex={isTabStop ? 0 : -1}
                  onClick={() => handlePickRobotSkin(skin.index)}
                  onKeyDown={(e) => {
                    const count = ROBOT_SKINS.length;
                    let nextIdx = -1;
                    if (e.key === 'ArrowRight' || e.key === 'ArrowDown') nextIdx = (idx + 1) % count;
                    else if (e.key === 'ArrowLeft' || e.key === 'ArrowUp')
                      nextIdx = (idx - 1 + count) % count;
                    else if (e.key === 'Home') nextIdx = 0;
                    else if (e.key === 'End') nextIdx = count - 1;
                    if (nextIdx >= 0) {
                      e.preventDefault();
                      handlePickRobotSkin(ROBOT_SKINS[nextIdx].index);
                      radioRefs.current[nextIdx]?.focus();
                    }
                  }}
                  className={`group flex flex-col items-center gap-2 rounded-xl border p-2.5 text-center transition-colors ${
                    selected
                      ? 'kimiko-accent-border kimiko-accent-tint'
                      : 'border-white/8 bg-[#171A28] hover:border-white/20 hover:bg-[#1E2234]'
                  }`}
                >
                  <div className="flex h-16 w-16 items-center justify-center rounded-lg bg-[#0D0F18] p-1">
                    <img
                      src={skin.texture}
                      alt={`Скин робота номер ${skin.index}`}
                      width={56}
                      height={56}
                      decoding="async"
                      className="pixelated h-14 w-14 object-contain transition-transform duration-150 group-hover:scale-105"
                    />
                  </div>
                  <span
                    className={`font-mono text-[11px] font-medium tabular-nums ${
                      selected ? 'text-[#EFEFF7]' : 'text-[#B8B9CC]'
                    }`}
                  >
                    #{skin.index}
                  </span>
                </button>
              );
            })}
          </div>
        </div>
      </div>
    </section>
  );
}
