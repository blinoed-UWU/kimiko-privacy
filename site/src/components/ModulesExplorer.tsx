import { useEffect, useMemo, useRef, useState } from 'react';
import { ChevronDown, Search, SlidersHorizontal, Sparkles, X } from 'lucide-react';
import modulesRaw from '../data/modules.json';
import type { CategoryFilter, ModModule, ModuleCategory } from '../types';

const ALL_MODULES: ModModule[] = modulesRaw as ModModule[];

const VALID_FILTERS: CategoryFilter[] = ['all', 'Visuals', 'Utils', 'Interface', 'recode153'];

function parseInitialParams(): { cat: CategoryFilter; q: string } {
  if (typeof window === 'undefined') return { cat: 'all', q: '' };
  const params = new URLSearchParams(window.location.search);
  const rawCat = params.get('cat') as CategoryFilter | null;
  const cat = rawCat && VALID_FILTERS.includes(rawCat) ? rawCat : 'all';
  const q = params.get('q') ?? '';
  return { cat, q };
}

const CATEGORY_BADGE_STYLE: Record<ModuleCategory, string> = {
  Visuals: 'border-white/12 bg-white/6 text-[#EFEFF7]',
  Utils: 'border-white/10 bg-[#11131E] text-[#B8B9CC]',
  Interface: 'border-white/10 bg-[#0D101A] text-[#B8B9CC]',
};

export function ModulesExplorer() {
  const initial = useMemo(parseInitialParams, []);
  const [category, setCategory] = useState<CategoryFilter>(initial.cat);
  const [query, setQuery] = useState<string>(initial.q);
  const [expandedIds, setExpandedIds] = useState<Record<string, boolean>>({});
  const searchInputRef = useRef<HTMLInputElement>(null);
  const tabRefs = useRef<(HTMLButtonElement | null)[]>([]);

  // Sync URL query params (?cat=...&q=...) without polluting browser history stack
  useEffect(() => {
    const url = new URL(window.location.href);
    if (category === 'all') url.searchParams.delete('cat');
    else url.searchParams.set('cat', category);

    const trimmed = query.trim();
    if (!trimmed) url.searchParams.delete('q');
    else url.searchParams.set('q', trimmed);

    window.history.replaceState(null, '', url.toString());
  }, [category, query]);

  // Listen to browser back/forward navigation
  useEffect(() => {
    const onPopState = () => {
      const next = parseInitialParams();
      setCategory(next.cat);
      setQuery(next.q);
    };
    window.addEventListener('popstate', onPopState);
    return () => window.removeEventListener('popstate', onPopState);
  }, []);

  // '/' keyboard shortcut focuses the search input when no text control is focused
  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key !== '/' || e.metaKey || e.ctrlKey || e.altKey) return;
      const tag = (e.target as HTMLElement | null)?.tagName;
      if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return;
      e.preventDefault();
      searchInputRef.current?.focus();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, []);

  const counts = useMemo(() => {
    let visuals = 0;
    let utils = 0;
    let iface = 0;
    let recode = 0;
    for (const m of ALL_MODULES) {
      if (m.category === 'Visuals') visuals++;
      else if (m.category === 'Utils') utils++;
      else if (m.category === 'Interface') iface++;
      if (m.recode153) recode++;
    }
    return { all: ALL_MODULES.length, Visuals: visuals, Utils: utils, Interface: iface, recode153: recode };
  }, []);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return ALL_MODULES.filter((mod) => {
      if (category === 'recode153' && !mod.recode153) return false;
      if (category !== 'all' && category !== 'recode153' && mod.category !== category) return false;
      if (!q) return true;
      if (mod.name.toLowerCase().includes(q)) return true;
      if (mod.className.toLowerCase().includes(q)) return true;
      if (mod.description.toLowerCase().includes(q)) return true;
      return mod.settings.some(
        (s) => s.name.toLowerCase().includes(q) || (s.description?.toLowerCase().includes(q) ?? false)
      );
    });
  }, [category, query]);

  const toggleExpand = (id: string) => {
    setExpandedIds((prev) => ({ ...prev, [id]: !prev[id] }));
  };

  const resetFilters = () => {
    setCategory('all');
    setQuery('');
    searchInputRef.current?.focus();
  };

  const tabs: { id: CategoryFilter; label: string; count: number }[] = [
    { id: 'all', label: 'Все', count: counts.all },
    { id: 'Visuals', label: 'Visuals', count: counts.Visuals },
    { id: 'Utils', label: 'Utils', count: counts.Utils },
    { id: 'Interface', label: 'Interface', count: counts.Interface },
    { id: 'recode153', label: 'Recode 1.5.3', count: counts.recode153 },
  ];

  return (
    <section
      id="modules"
      aria-labelledby="modules-heading"
      className="mx-auto max-w-7xl border-t border-white/8 px-4 py-16 sm:px-6 sm:py-20 lg:px-8"
    >
      <div className="flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
        <div>
          <h2 id="modules-heading" className="font-display text-2xl font-bold text-[#EFEFF7] sm:text-3xl">
            Полный каталог модулей ({ALL_MODULES.length})
          </h2>
          <p className="mt-2 max-w-2xl text-sm leading-relaxed text-[#B8B9CC]">
            Автоматически извлечено из <code translate="no" className="font-mono text-xs text-[#EFEFF7]">ModuleManager.java</code> и классов{' '}
            <code translate="no" className="font-mono text-xs text-[#EFEFF7]">impl/</code>: реальные описания и настройки каждого модуля.
          </p>
        </div>

        <div className="font-mono text-xs text-[#8E90A8] tabular-nums" aria-live="polite">
          Показано {filtered.length} из {ALL_MODULES.length}
        </div>
      </div>

      {/* Filter & Search Toolbar */}
      <div className="kimiko-panel mt-6 rounded-2xl p-3.5 sm:p-4">
        <div className="flex flex-col gap-3 lg:flex-row lg:items-center lg:justify-between">
          {/* Category Tablist */}
          <div
            role="tablist"
            aria-label="Фильтр модулей по категориям"
            className="flex flex-wrap gap-1.5"
          >
            {tabs.map((tab, idx) => {
              const active = category === tab.id;
              return (
                <button
                  key={tab.id}
                  ref={(el) => {
                    tabRefs.current[idx] = el;
                  }}
                  id={`modules-tab-${tab.id}`}
                  type="button"
                  role="tab"
                  aria-selected={active}
                  aria-controls="modules-tabpanel"
                  tabIndex={active ? 0 : -1}
                  onClick={() => setCategory(tab.id)}
                  onKeyDown={(e) => {
                    const count = tabs.length;
                    let nextIdx = -1;
                    if (e.key === 'ArrowRight') nextIdx = (idx + 1) % count;
                    else if (e.key === 'ArrowLeft') nextIdx = (idx - 1 + count) % count;
                    else if (e.key === 'Home') nextIdx = 0;
                    else if (e.key === 'End') nextIdx = count - 1;
                    if (nextIdx >= 0) {
                      e.preventDefault();
                      setCategory(tabs[nextIdx].id);
                      tabRefs.current[nextIdx]?.focus();
                    }
                  }}
                  className={`inline-flex min-h-10 items-center gap-2 rounded-xl border px-3 py-1.5 text-xs font-semibold transition-colors ${
                    active
                      ? 'kimiko-accent-border kimiko-accent-tint text-[#EFEFF7]'
                      : 'border-white/6 bg-[#171A28] text-[#B8B9CC] hover:border-white/16 hover:text-[#EFEFF7]'
                  }`}
                >
                  {tab.id === 'recode153' && (
                    <Sparkles
                      className="h-3.5 w-3.5 shrink-0"
                      style={{ color: 'var(--accent-text)' }}
                      aria-hidden="true"
                    />
                  )}
                  <span translate={tab.id === 'all' ? 'yes' : 'no'}>{tab.label}</span>
                  <span className="rounded-md bg-black/30 px-1.5 py-0.5 font-mono text-[11px] text-[#B8B9CC] tabular-nums">
                    {tab.count}
                  </span>
                </button>
              );
            })}
          </div>

          {/* Search input with '/' shortcut */}
          <div className="relative w-full lg:w-80">
            <label htmlFor="module-search-input" className="sr-only">
              Поиск по 88 модулям Kimiko Privacy
            </label>
            <Search
              className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-[#8E90A8]"
              aria-hidden="true"
            />
            <input
              ref={searchInputRef}
              id="module-search-input"
              name="moduleSearch"
              type="search"
              autoComplete="off"
              spellCheck={false}
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Поиск модуля или настройки…"
              className="min-h-10 w-full rounded-xl border border-white/10 bg-[#0D0F18] py-2 pr-14 pl-9 text-sm text-[#EFEFF7] placeholder:text-[#8E90A8] transition-colors focus:border-[var(--accent)]"
            />
            {query ? (
              <button
                type="button"
                onClick={() => {
                  setQuery('');
                  searchInputRef.current?.focus();
                }}
                aria-label="Очистить строку поиска"
                className="absolute top-1/2 right-2 flex h-7 w-7 -translate-y-1/2 items-center justify-center rounded-lg text-[#B8B9CC] transition-colors hover:bg-white/10 hover:text-[#EFEFF7]"
              >
                <X className="h-4 w-4" aria-hidden="true" />
              </button>
            ) : (
              <kbd
                aria-hidden="true"
                className="pointer-events-none absolute top-1/2 right-3 hidden -translate-y-1/2 rounded border border-white/12 bg-[#171A28] px-1.5 py-0.5 font-mono text-[11px] text-[#8E90A8] sm:inline-block"
              >
                /
              </kbd>
            )}
          </div>
        </div>
      </div>

      {/* Results Grid or Empty State */}
      <div
        id="modules-tabpanel"
        role="tabpanel"
        aria-labelledby={`modules-tab-${category}`}
        className="mt-6"
      >
        {filtered.length === 0 ? (
          <div className="kimiko-surface flex flex-col items-center justify-center rounded-2xl px-6 py-14 text-center">
            <p className="text-base font-semibold text-[#EFEFF7]">
              Ни один модуль не соответствует фильтру
            </p>
            <p className="mt-1.5 max-w-md text-sm text-[#B8B9CC]">
              По запросу «{query.trim() || category}» ничего не найдено. Очистите строку поиска или
              переключите категорию на «Все».
            </p>
            <button
              type="button"
              onClick={resetFilters}
              className="kimiko-cta mt-5 inline-flex min-h-10 items-center gap-2 rounded-xl px-4 py-2 text-xs font-semibold"
            >
              Сбросить фильтры
            </button>
          </div>
        ) : (
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {filtered.map((mod) => {
            const expanded = Boolean(expandedIds[mod.id]);
            const settingsCount = mod.settings.length;
            return (
              <article
                key={mod.id}
                className={`module-card-auto kimiko-surface flex flex-col justify-between rounded-2xl p-4 transition-colors ${
                  mod.recode153 ? 'hover:border-white/22' : 'hover:border-white/16'
                }`}
              >
                <div>
                  <div className="flex items-start justify-between gap-2">
                    <h3
                      translate="no"
                      className="min-w-0 font-display text-sm font-semibold text-[#EFEFF7] break-words"
                    >
                      {mod.name}
                    </h3>
                    <div className="flex shrink-0 items-center gap-1.5">
                      {mod.recode153 && (
                        <span
                          translate="no"
                          className="rounded-md px-1.5 py-0.5 font-mono text-[10px] font-semibold"
                          style={{
                            backgroundColor: 'color-mix(in srgb, var(--accent) 18%, #11131E)',
                            color: 'var(--accent-text)',
                          }}
                        >
                          1.5.3
                        </span>
                      )}
                      <span
                        translate="no"
                        className={`rounded-md border px-1.5 py-0.5 font-mono text-[10px] ${CATEGORY_BADGE_STYLE[mod.category]}`}
                      >
                        {mod.category}
                      </span>
                    </div>
                  </div>

                  <p className="mt-2 text-xs leading-relaxed text-[#B8B9CC]">{mod.description}</p>
                </div>

                <div className="mt-3.5 border-t border-white/6 pt-2.5">
                  {settingsCount > 0 ? (
                    <>
                      <button
                        type="button"
                        aria-expanded={expanded}
                        aria-controls={`settings-${mod.id}`}
                        onClick={() => toggleExpand(mod.id)}
                        className="flex min-h-8 w-full items-center justify-between gap-2 rounded-lg px-2 py-1 text-left text-xs font-medium text-[#B8B9CC] transition-colors hover:bg-white/6 hover:text-[#EFEFF7]"
                      >
                        <span className="flex items-center gap-1.5">
                          <SlidersHorizontal className="h-3.5 w-3.5 text-[#8E90A8]" aria-hidden="true" />
                          <span>
                            Настройки ({settingsCount})
                          </span>
                        </span>
                        <ChevronDown
                          className={`h-3.5 w-3.5 text-[#8E90A8] transition-transform duration-150 ${
                            expanded ? 'rotate-180' : ''
                          }`}
                          aria-hidden="true"
                        />
                      </button>

                      {expanded && (
                        <ul
                          id={`settings-${mod.id}`}
                          className="mt-2 max-h-56 space-y-1.5 overflow-y-auto rounded-xl border border-white/8 bg-[#0E1019] p-2.5"
                          style={{ overscrollBehavior: 'contain' }}
                        >
                          {mod.settings.map((setting) => (
                            <li
                              key={`${mod.id}-${setting.type}-${setting.name}`}
                              className="flex flex-col gap-0.5 border-b border-white/6 pb-1.5 last:border-b-0 last:pb-0"
                            >
                              <div className="flex items-center justify-between gap-2">
                                <span className="text-xs font-medium text-[#EFEFF7]">
                                  {setting.name}
                                </span>
                                <span className="shrink-0 rounded bg-white/6 px-1.5 py-0.5 font-mono text-[10px] text-[#8E90A8]">
                                  {setting.typeLabel}
                                </span>
                              </div>
                              {setting.description && (
                                <span className="text-[11px] leading-snug text-[#8E90A8]">
                                  {setting.description}
                                </span>
                              )}
                            </li>
                          ))}
                        </ul>
                      )}
                    </>
                  ) : (
                    <div className="flex min-h-8 items-center justify-between px-2 text-[11px] text-[#8E90A8]">
                      <span>Включение и бинд в ClickGUI</span>
                      <span translate="no" className="font-mono text-[10px]">
                        {mod.className}
                      </span>
                    </div>
                  )}
                </div>
              </article>
            );
          })}
          </div>
        )}
      </div>
    </section>
  );
}
