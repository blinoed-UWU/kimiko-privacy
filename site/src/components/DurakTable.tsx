import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { CheckCircle2, Hand, RotateCcw, Shield, Swords } from 'lucide-react';
import cardAtlasRaw from '../data/card-atlas.json';
import type { CardAtlasSpec } from '../types';

const ATLAS: CardAtlasSpec = cardAtlasRaw as CardAtlasSpec;

// Verbatim Card.java helpers
function suitOf(card: number): number {
  return Math.floor(card / 9);
}

function rankOf(card: number): number {
  return card % 9;
}

function beats(attack: number, defense: number, trumpSuit: number): boolean {
  if (attack < 0 || attack >= 36 || defense < 0 || defense >= 36) return false;
  if (suitOf(defense) === suitOf(attack)) {
    return rankOf(defense) > rankOf(attack);
  }
  return suitOf(defense) === trumpSuit && suitOf(attack) !== trumpSuit;
}

function sortValue(card: number, trumpSuit: number): number {
  const trump = suitOf(card) === trumpSuit;
  return (trump ? 100 : suitOf(card) * 10) + rankOf(card);
}

function cardLabel(card: number): string {
  return `${ATLAS.ranks[rankOf(card)]}${ATLAS.suitSymbols[suitOf(card)]}`;
}

function cardAccessibleName(card: number): string {
  return `${ATLAS.ranks[rankOf(card)]} ${ATLAS.suitNames[suitOf(card)]}`;
}

function sortHand(hand: number[], trumpSuit: number): number[] {
  return [...hand].sort((a, b) => sortValue(a, trumpSuit) - sortValue(b, trumpSuit));
}

function shuffleDeck(): number[] {
  const arr = Array.from({ length: 36 }, (_, i) => i);
  for (let i = arr.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [arr[i], arr[j]] = [arr[j], arr[i]];
  }
  return arr;
}

interface BattleSlot {
  attack: number;
  defense: number | null;
}

type Actor = 'player' | 'bot';
type GameOutcome = 'playing' | 'player-won' | 'bot-won' | 'draw';

interface DurakState {
  deck: number[];
  trumpCard: number;
  trumpSuit: number;
  playerHand: number[];
  botHand: number[];
  slots: BattleSlot[];
  attacker: Actor;
  discardCount: number;
  status: string;
  outcome: GameOutcome;
  botThinking: boolean;
}

function createInitialGame(): DurakState {
  const deck = shuffleDeck();
  const trumpCard = deck[0]; // Bottom of deck
  const trumpSuit = suitOf(trumpCard);
  const playerHand = sortHand(deck.splice(deck.length - 6, 6), trumpSuit);
  const botHand = sortHand(deck.splice(deck.length - 6, 6), trumpSuit);

  return {
    deck,
    trumpCard,
    trumpSuit,
    playerHand,
    botHand,
    slots: [],
    attacker: 'player',
    discardCount: 0,
    status: `Ваш ход. Козырь — ${ATLAS.suitNames[trumpSuit]} (${ATLAS.suitSymbols[trumpSuit]}). Выберите карту для атаки.`,
    outcome: 'playing',
    botThinking: false,
  };
}

function tableRanks(slots: BattleSlot[]): Set<number> {
  const set = new Set<number>();
  for (const s of slots) {
    set.add(rankOf(s.attack));
    if (s.defense !== null) set.add(rankOf(s.defense));
  }
  return set;
}

function drawUpToSix(
  deck: number[],
  firstHand: number[],
  secondHand: number[],
  trumpSuit: number
): { deck: number[]; first: number[]; second: number[] } {
  const nextDeck = [...deck];
  const first = [...firstHand];
  const second = [...secondHand];

  while (first.length < 6 && nextDeck.length > 0) {
    first.push(nextDeck.pop()!);
  }
  while (second.length < 6 && nextDeck.length > 0) {
    second.push(nextDeck.pop()!);
  }

  return {
    deck: nextDeck,
    first: sortHand(first, trumpSuit),
    second: sortHand(second, trumpSuit),
  };
}

function checkOutcome(deckLen: number, playerLen: number, botLen: number): GameOutcome {
  if (deckLen > 0) return 'playing';
  if (playerLen === 0 && botLen === 0) return 'draw';
  if (playerLen === 0) return 'player-won';
  if (botLen === 0) return 'bot-won';
  return 'playing';
}

interface CardSpriteProps {
  card?: number;
  faceDown?: boolean;
  className?: string;
}

function CardSprite({ card = 0, faceDown = false, className = '' }: CardSpriteProps) {
  const sx = faceDown ? ATLAS.backX : rankOf(card) * ATLAS.cardWidth;
  const sy = faceDown ? ATLAS.backY : suitOf(card) * ATLAS.cardHeight;

  const widthPct = (ATLAS.atlasWidth / ATLAS.cardWidth) * 100;
  const heightPct = (ATLAS.atlasHeight / ATLAS.cardHeight) * 100;
  const shiftXPct = -(sx / ATLAS.atlasWidth) * 100;
  const shiftYPct = -(sy / ATLAS.atlasHeight) * 100;

  return (
    <span
      className={`relative block overflow-hidden rounded-lg bg-[#11131E] shadow-md ring-1 ring-white/15 ${className}`}
      style={{
        aspectRatio: `${ATLAS.cardWidth} / ${ATLAS.cardHeight}`,
        contain: 'paint',
      }}
    >
      <img
        src="./assets/cards/atlas.png"
        alt=""
        width={ATLAS.atlasWidth}
        height={ATLAS.atlasHeight}
        decoding="async"
        draggable={false}
        className="pointer-events-none block max-w-none select-none"
        style={{
          width: `${widthPct}%`,
          height: `${heightPct}%`,
          transform: `translate3d(${shiftXPct}%, ${shiftYPct}%, 0)`,
        }}
      />
    </span>
  );
}

export function DurakTable() {
  const [game, setGame] = useState<DurakState>(() => createInitialGame());
  const timerRef = useRef<number | null>(null);

  const clearPendingTimer = useCallback(() => {
    if (timerRef.current !== null) {
      window.clearTimeout(timerRef.current);
      timerRef.current = null;
    }
  }, []);

  useEffect(() => clearPendingTimer, [clearPendingTimer]);

  const startNewDeal = useCallback(() => {
    clearPendingTimer();
    setGame(createInitialGame());
  }, [clearPendingTimer]);

  // Bot turn automation whenever botThinking === true
  useEffect(() => {
    if (!game.botThinking || game.outcome !== 'playing') return;

    clearPendingTimer();
    timerRef.current = window.setTimeout(() => {
      setGame((prev) => {
        if (!prev.botThinking || prev.outcome !== 'playing') return prev;

        // Case 1: Player attacked -> Bot must defend the undefended slot
        if (prev.attacker === 'player') {
          const undefIdx = prev.slots.findIndex((s) => s.defense === null);
          if (undefIdx === -1) {
            return { ...prev, botThinking: false };
          }
          const attackCard = prev.slots[undefIdx].attack;
          const candidates = prev.botHand
            .filter((c) => beats(attackCard, c, prev.trumpSuit))
            .sort((a, b) => sortValue(a, prev.trumpSuit) - sortValue(b, prev.trumpSuit));

          if (candidates.length > 0) {
            const chosen = candidates[0];
            const nextBotHand = prev.botHand.filter((c) => c !== chosen);
            const nextSlots = prev.slots.map((s, idx) =>
              idx === undefIdx ? { ...s, defense: chosen } : s
            );

            // Check if player or bot emptied hand with empty deck
            if (prev.deck.length === 0 && (prev.playerHand.length === 0 || nextBotHand.length === 0)) {
              const outcome = checkOutcome(0, prev.playerHand.length, nextBotHand.length);
              return {
                ...prev,
                botHand: nextBotHand,
                slots: nextSlots,
                botThinking: false,
                outcome,
                status:
                  outcome === 'player-won'
                    ? `Бот отбился ${cardLabel(chosen)}, но у вас закончились карты — победа!`
                    : outcome === 'bot-won'
                      ? `Бот отбился последней картой ${cardLabel(chosen)} и выиграл раздачу.`
                      : 'Ничья — у обоих игроков одновременно закончились карты.',
              };
            }

            return {
              ...prev,
              botHand: nextBotHand,
              slots: nextSlots,
              botThinking: false,
              status: `Бот отбился ${cardLabel(chosen)}. Подкиньте карту подходящего достоинства или нажмите «Бито».`,
            };
          }

          // Bot cannot defend -> Bot takes all table cards
          const tableCards = prev.slots.flatMap((s) =>
            s.defense !== null ? [s.attack, s.defense] : [s.attack]
          );
          const mergedBot = sortHand([...prev.botHand, ...tableCards], prev.trumpSuit);
          const { deck, first: nextPlayer, second: nextBot } = drawUpToSix(
            prev.deck,
            prev.playerHand,
            mergedBot,
            prev.trumpSuit
          );
          const outcome = checkOutcome(deck.length, nextPlayer.length, nextBot.length);

          return {
            ...prev,
            deck,
            playerHand: nextPlayer,
            botHand: nextBot,
            slots: [],
            attacker: 'player',
            botThinking: false,
            outcome,
            status:
              outcome === 'player-won'
                ? 'Бот не смог отбиться и забрал карты. Победа — у вас не осталось карт!'
                : 'Бот не смог отбиться и забрал стол. Снова ваш ход.',
          };
        }

        // Case 2: Bot is attacker -> start new attack or throw in (подкинуть)
        const ranks = tableRanks(prev.slots);
        if (prev.slots.length === 0) {
          if (prev.botHand.length === 0) {
            return {
              ...prev,
              botThinking: false,
              outcome: checkOutcome(prev.deck.length, prev.playerHand.length, 0),
              status: 'У бота закончились карты — раздача завершена.',
            };
          }
          const sortedBot = sortHand(prev.botHand, prev.trumpSuit);
          const lead = sortedBot[0];
          const nextBotHand = prev.botHand.filter((c) => c !== lead);
          return {
            ...prev,
            botHand: nextBotHand,
            slots: [{ attack: lead, defense: null }],
            botThinking: false,
            status: `Бот пошёл с ${cardLabel(lead)}. Отбейте карту или нажмите «Взять».`,
          };
        }

        // Bot decides whether to throw in another card
        const canThrowIn =
          prev.slots.length < 6 &&
          prev.playerHand.length > 0 &&
          prev.slots.every((s) => s.defense !== null);

        if (canThrowIn) {
          const throwable = prev.botHand
            .filter((c) => ranks.has(rankOf(c)))
            .filter((c) => suitOf(c) !== prev.trumpSuit || prev.deck.length === 0)
            .sort((a, b) => sortValue(a, prev.trumpSuit) - sortValue(b, prev.trumpSuit));

          if (throwable.length > 0) {
            const extra = throwable[0];
            const nextBotHand = prev.botHand.filter((c) => c !== extra);
            return {
              ...prev,
              botHand: nextBotHand,
              slots: [...prev.slots, { attack: extra, defense: null }],
              botThinking: false,
              status: `Бот подкинул ${cardLabel(extra)}. Отбейте или нажмите «Взять».`,
            };
          }
        }

        // Bot declares Бито
        const cleared = prev.slots.reduce((acc, s) => acc + (s.defense !== null ? 2 : 1), 0);
        const { deck, first: nextBot, second: nextPlayer } = drawUpToSix(
          prev.deck,
          prev.botHand,
          prev.playerHand,
          prev.trumpSuit
        );
        const outcome = checkOutcome(deck.length, nextPlayer.length, nextBot.length);

        return {
          ...prev,
          deck,
          botHand: nextBot,
          playerHand: nextPlayer,
          slots: [],
          attacker: 'player',
          discardCount: prev.discardCount + cleared,
          botThinking: false,
          outcome,
          status:
            outcome === 'player-won'
              ? 'Отбой! У вас закончились карты — победа!'
              : outcome === 'bot-won'
                ? 'Отбой! Бот вышел первым и выиграл раздачу.'
                : outcome === 'draw'
                  ? 'Отбой! Ничья.'
                  : 'Бот сказал «Бито». Теперь ваш ход — выберите карту для атаки.',
        };
      });
    }, 300);

    return clearPendingTimer;
  }, [game.botThinking, game.outcome, clearPendingTimer]);

  // Determine which cards in player's hand are currently legal to play
  const playableCards = useMemo(() => {
    const set = new Set<number>();
    if (game.outcome !== 'playing' || game.botThinking) return set;

    if (game.attacker === 'player') {
      const undefendedCount = game.slots.filter((s) => s.defense === null).length;
      if (undefendedCount > 0 || game.slots.length >= 6 || game.botHand.length === 0) {
        return set;
      }
      if (game.slots.length === 0) {
        for (const c of game.playerHand) set.add(c);
        return set;
      }
      const allowedRanks = tableRanks(game.slots);
      for (const c of game.playerHand) {
        if (allowedRanks.has(rankOf(c))) set.add(c);
      }
      return set;
    }

    // Player is defending
    const undef = game.slots.find((s) => s.defense === null);
    if (!undef) return set;
    for (const c of game.playerHand) {
      if (beats(undef.attack, c, game.trumpSuit)) set.add(c);
    }
    return set;
  }, [game]);

  const handlePlayCard = (card: number) => {
    if (!playableCards.has(card)) return;

    setGame((prev) => {
      if (prev.outcome !== 'playing' || prev.botThinking) return prev;

      if (prev.attacker === 'player') {
        const nextHand = prev.playerHand.filter((c) => c !== card);
        return {
          ...prev,
          playerHand: nextHand,
          slots: [...prev.slots, { attack: card, defense: null }],
          botThinking: true,
          status: `Вы пошли картой ${cardLabel(card)}. Бот оценивает защиту…`,
        };
      }

      // Player defends undefended slot
      const undefIdx = prev.slots.findIndex((s) => s.defense === null);
      if (undefIdx === -1) return prev;
      const nextHand = prev.playerHand.filter((c) => c !== card);
      const nextSlots = prev.slots.map((s, idx) =>
        idx === undefIdx ? { ...s, defense: card } : s
      );

      if (prev.deck.length === 0 && (nextHand.length === 0 || prev.botHand.length === 0)) {
        const outcome = checkOutcome(0, nextHand.length, prev.botHand.length);
        return {
          ...prev,
          playerHand: nextHand,
          slots: nextSlots,
          botThinking: false,
          outcome,
          status:
            outcome === 'player-won'
              ? `Вы отбились последней картой ${cardLabel(card)} — победа!`
              : outcome === 'bot-won'
                ? 'Бот остался без карт и выиграл раздачу.'
                : 'Ничья — карты закончились одновременно.',
        };
      }

      return {
        ...prev,
        playerHand: nextHand,
        slots: nextSlots,
        botThinking: true,
        status: `Вы отбились ${cardLabel(card)}. Бот решает, подкидывать ли ещё…`,
      };
    });
  };

  const canBito =
    game.outcome === 'playing' &&
    !game.botThinking &&
    game.attacker === 'player' &&
    game.slots.length > 0 &&
    game.slots.every((s) => s.defense !== null);

  const canTake =
    game.outcome === 'playing' &&
    !game.botThinking &&
    game.attacker === 'bot' &&
    game.slots.some((s) => s.defense === null);

  const handleBito = () => {
    if (!canBito) return;
    setGame((prev) => {
      const cleared = prev.slots.reduce((acc, s) => acc + (s.defense !== null ? 2 : 1), 0);
      const { deck, first: nextPlayer, second: nextBot } = drawUpToSix(
        prev.deck,
        prev.playerHand,
        prev.botHand,
        prev.trumpSuit
      );
      const outcome = checkOutcome(deck.length, nextPlayer.length, nextBot.length);

      return {
        ...prev,
        deck,
        playerHand: nextPlayer,
        botHand: nextBot,
        slots: [],
        attacker: 'bot',
        discardCount: prev.discardCount + cleared,
        outcome,
        botThinking: outcome === 'playing',
        status:
          outcome === 'player-won'
            ? 'Бито! Вы выиграли раздачу.'
            : outcome === 'bot-won'
              ? 'Бито! У бота закончились карты.'
              : outcome === 'draw'
                ? 'Бито! Ничья.'
                : 'Бито. Ход переходит к боту…',
      };
    });
  };

  const handleTake = () => {
    if (!canTake) return;
    setGame((prev) => {
      const tableCards = prev.slots.flatMap((s) =>
        s.defense !== null ? [s.attack, s.defense] : [s.attack]
      );
      const mergedPlayer = sortHand([...prev.playerHand, ...tableCards], prev.trumpSuit);
      const { deck, first: nextBot, second: nextPlayer } = drawUpToSix(
        prev.deck,
        prev.botHand,
        mergedPlayer,
        prev.trumpSuit
      );
      const outcome = checkOutcome(deck.length, nextPlayer.length, nextBot.length);

      return {
        ...prev,
        deck,
        botHand: nextBot,
        playerHand: nextPlayer,
        slots: [],
        attacker: 'bot',
        outcome,
        botThinking: outcome === 'playing',
        status:
          outcome === 'bot-won'
            ? 'Вы забрали карты, а у бота пустая рука — бот победил.'
            : 'Вы забрали карты со стола. Бот ходит снова…',
      };
    });
  };

  const isRedTrump = game.trumpSuit <= 1;

  return (
    <section
      id="durak"
      aria-labelledby="durak-heading"
      className="mx-auto max-w-7xl overflow-x-clip border-t border-white/8 px-4 py-16 sm:px-6 sm:py-20 lg:px-8"
    >
      <div className="flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
        <div>
          <div className="inline-flex items-center gap-2 rounded-lg border border-white/10 bg-[#171A28] px-2.5 py-1 text-[11px] font-medium text-[#B8B9CC]">
            <span>Интерактивное демо встроенного стола</span>
            <code translate="no" className="font-mono text-[#EFEFF7]">
              CardsScreen
            </code>
          </div>
          <h2 id="durak-heading" className="mt-3 font-display text-2xl font-bold text-[#EFEFF7] sm:text-3xl">
            Мини-стол «Подкидной Дурак»
          </h2>
          <p className="mt-2 max-w-2xl text-sm leading-relaxed text-[#B8B9CC]">
            Сыграйте партию против бота на реальном спрайт-атласе{' '}
            <code translate="no" className="font-mono text-xs text-[#EFEFF7]">atlas.png</code> (2048×1024,
            сетка 9×4 из <code translate="no" className="font-mono text-xs text-[#EFEFF7]">Card.java</code>). В
            самом клиенте также доступны онлайн-лобби, перевод ПКМ и эмоции.
          </p>
        </div>

        <button
          type="button"
          onClick={startNewDeal}
          className="inline-flex min-h-10 w-fit items-center gap-2 rounded-xl border border-white/12 bg-[#171A28] px-4 py-2 text-xs font-semibold text-[#EFEFF7] transition-colors hover:border-white/24 hover:bg-[#1E2234]"
        >
          <RotateCcw className="h-3.5 w-3.5" aria-hidden="true" />
          <span>Новая раздача</span>
        </button>
      </div>

      {/* Main Obsidian Felt Card Table */}
      <div
        className="kimiko-panel relative mt-7 overflow-hidden rounded-3xl p-4 sm:p-6"
        style={{
          background:
            'radial-gradient(ellipse 80% 65% at 50% 48%, color-mix(in srgb, var(--accent) 11%, #141827), #0B0D16 82%)',
        }}
      >
        {/* Top Row: Opponent Hand + Match Stats */}
        <div className="flex flex-wrap items-center justify-between gap-4 border-b border-white/8 pb-4">
          <div className="flex items-center gap-3">
            <span className="rounded-lg border border-white/10 bg-[#11131E] px-2.5 py-1 text-xs font-semibold text-[#EFEFF7]">
              Бот Kimiko
            </span>
            <span className="font-mono text-xs text-[#B8B9CC] tabular-nums">
              Карт: {game.botHand.length}
            </span>
          </div>

          {/* Opponent Face-Down Card Fan */}
          <div
            role="img"
            aria-label={`У бота ${game.botHand.length} карт рубашкой вверх`}
            className="flex items-center justify-center -space-x-5 sm:-space-x-4"
          >
            {game.botHand.slice(0, 9).map((_, idx) => (
              <div
                key={`bot-card-${idx}`}
                className="w-10 transition-transform sm:w-12"
                style={{
                  transform: `rotate(${(idx - (Math.min(game.botHand.length, 9) - 1) / 2) * 3}deg)`,
                }}
              >
                <CardSprite faceDown />
              </div>
            ))}
            {game.botHand.length > 9 && (
              <span className="ml-6 rounded-md bg-[#11131E] px-2 py-0.5 font-mono text-xs text-[#B8B9CC]">
                +{game.botHand.length - 9}
              </span>
            )}
          </div>

          <div className="flex items-center gap-3 font-mono text-xs text-[#B8B9CC] tabular-nums">
            <span>
              Козырь:{' '}
              <strong className={isRedTrump ? 'text-[#FF8A9E]' : 'text-[#EFEFF7]'}>
                {ATLAS.suitSymbols[game.trumpSuit]} {ATLAS.suitNames[game.trumpSuit]}
              </strong>
            </span>
            <span className="text-[#8E90A8]">Отбой: {game.discardCount}</span>
          </div>
        </div>

        {/* Middle Row: Deck + Trump Column | 6 Battle Slots */}
        <div className="grid grid-cols-1 gap-6 py-6 lg:grid-cols-12 lg:items-center">
          {/* Deck + Trump Underlay */}
          <div className="flex items-center justify-center gap-4 lg:col-span-3 lg:flex-col">
            <div className="relative flex h-32 w-28 items-center justify-center">
              {game.deck.length > 0 ? (
                <>
                  {/* Trump card sticking out horizontally beneath the deck */}
                  <div
                    className="absolute right-0 w-16 rotate-90 shadow-lg"
                    title={`Козырь: ${cardAccessibleName(game.trumpCard)}`}
                  >
                    <CardSprite card={game.trumpCard} />
                  </div>
                  {game.deck.length > 1 && (
                    <div className="relative -translate-x-3 w-16 shadow-xl">
                      <CardSprite faceDown />
                    </div>
                  )}
                </>
              ) : (
                <div className="flex h-24 w-18 flex-col items-center justify-center rounded-xl border border-dashed border-white/18 bg-[#11131E]/60 text-center">
                  <span
                    className={`text-2xl ${isRedTrump ? 'text-[#FF8A9E]' : 'text-[#EFEFF7]'}`}
                    aria-hidden="true"
                  >
                    {ATLAS.suitSymbols[game.trumpSuit]}
                  </span>
                  <span className="mt-0.5 text-[10px] text-[#8E90A8]">Пусто</span>
                </div>
              )}
            </div>

            <div className="text-center">
              <div className="font-mono text-xs font-semibold text-[#EFEFF7] tabular-nums">
                В колоде: {game.deck.length}
              </div>
              <div className="mt-0.5 text-[11px] text-[#8E90A8]">
                {game.attacker === 'player' ? 'Вы атакуете' : 'Вы защищаетесь'}
              </div>
            </div>
          </div>

          {/* 6 Battle Slots */}
          <div className="lg:col-span-9">
            <div
              role="group"
              aria-label="Игровой стол: 6 слотов боя"
              className="grid min-h-[156px] grid-cols-2 gap-3 rounded-2xl border border-white/8 bg-[#090A10]/45 p-3.5 sm:grid-cols-3 md:grid-cols-6"
            >
              {Array.from({ length: 6 }, (_, idx) => {
                const slot = game.slots[idx];
                return (
                  <div
                    key={`slot-${idx}`}
                    className="relative flex min-h-[124px] items-center justify-center rounded-xl border border-dashed border-white/10 bg-white/[0.015] p-2"
                  >
                    {slot ? (
                      <div className="relative h-24 w-[72px]">
                        <div
                          className="absolute top-0 left-0 w-16"
                          title={`Атака: ${cardAccessibleName(slot.attack)}`}
                        >
                          <CardSprite card={slot.attack} />
                        </div>
                        {slot.defense !== null && (
                          <div
                            className="absolute top-3 left-3 w-16 rotate-6 shadow-2xl"
                            title={`Защита: ${cardAccessibleName(slot.defense)}`}
                          >
                            <CardSprite card={slot.defense} />
                          </div>
                        )}
                      </div>
                    ) : (
                      <span className="font-mono text-[11px] text-white/18 tabular-nums">
                        #{idx + 1}
                      </span>
                    )}
                  </div>
                );
              })}
            </div>
          </div>
        </div>

        {/* Live Status Banner + Action Controls */}
        <div className="flex flex-col gap-3 rounded-2xl border border-white/8 bg-[#11131E]/90 px-4 py-3 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex min-w-0 items-center gap-2.5" aria-live="polite" role="status">
            {game.outcome !== 'playing' ? (
              <CheckCircle2
                className="h-4 w-4 shrink-0"
                style={{ color: 'var(--accent-text)' }}
                aria-hidden="true"
              />
            ) : game.attacker === 'player' ? (
              <Swords
                className="h-4 w-4 shrink-0"
                style={{ color: 'var(--accent-text)' }}
                aria-hidden="true"
              />
            ) : (
              <Shield
                className="h-4 w-4 shrink-0"
                style={{ color: 'var(--accent-text)' }}
                aria-hidden="true"
              />
            )}
            <span className="text-xs font-medium text-[#EFEFF7] sm:text-sm">{game.status}</span>
          </div>

          <div className="flex shrink-0 flex-wrap items-center gap-2">
            <button
              type="button"
              disabled={!canBito}
              onClick={handleBito}
              className={`min-h-9 rounded-xl px-4 py-1.5 text-xs font-semibold transition-colors ${
                canBito
                  ? 'kimiko-cta'
                  : 'cursor-not-allowed border border-white/6 bg-[#171A28] text-[#8E90A8] opacity-60'
              }`}
            >
              Бито
            </button>
            <button
              type="button"
              disabled={!canTake}
              onClick={handleTake}
              className={`inline-flex min-h-9 items-center gap-1.5 rounded-xl border px-3.5 py-1.5 text-xs font-semibold transition-colors ${
                canTake
                  ? 'border-[#FF7A90]/45 bg-[#3A1722] text-[#EFEFF7] hover:bg-[#4A1E2C]'
                  : 'cursor-not-allowed border-white/6 bg-[#171A28] text-[#8E90A8] opacity-60'
              }`}
            >
              <Hand className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Взять</span>
            </button>
          </div>
        </div>

        {/* Player Interactive Hand */}
        <div className="mt-5">
          <div className="mb-2.5 flex items-center justify-between text-xs">
            <span className="font-semibold text-[#EFEFF7]">
              Ваша рука ({game.playerHand.length})
            </span>
            <span className="text-[#8E90A8]">
              Доступные для хода карты подсвечены рамкой
            </span>
          </div>

          <div
            role="group"
            aria-label="Карты в вашей руке"
            className="flex flex-wrap items-end justify-center gap-2 sm:gap-2.5"
          >
            {game.playerHand.map((card) => {
              const playable = playableCards.has(card);
              const isTrump = suitOf(card) === game.trumpSuit;
              return (
                <button
                  key={`player-card-${card}`}
                  type="button"
                  disabled={!playable}
                  onClick={() => handlePlayCard(card)}
                  aria-label={`${cardAccessibleName(card)}${isTrump ? ', козырь' : ''}${
                    playable ? ', можно сыграть' : ', сейчас недоступна'
                  }`}
                  className={`group relative w-16 rounded-xl p-1 transition-transform duration-150 sm:w-[74px] ${
                    playable
                      ? 'cursor-pointer hover:-translate-y-2 focus-visible:-translate-y-2'
                      : 'cursor-not-allowed opacity-55'
                  }`}
                  style={
                    playable
                      ? {
                          boxShadow:
                            '0 0 0 1.5px var(--accent), 0 12px 24px -10px color-mix(in srgb, var(--accent) 55%, transparent)',
                        }
                      : undefined
                  }
                >
                  <CardSprite card={card} />
                  <span className="mt-1 block text-center font-mono text-[10px] font-medium text-[#EFEFF7]">
                    {cardLabel(card)}
                  </span>
                </button>
              );
            })}
            {game.playerHand.length === 0 && (
              <p className="py-4 text-sm text-[#B8B9CC]">
                В вашей руке не осталось карт. Нажмите «Новая раздача», чтобы сыграть ещё партию.
              </p>
            )}
          </div>
        </div>
      </div>
    </section>
  );
}
