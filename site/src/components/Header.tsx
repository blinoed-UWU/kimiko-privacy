import { useEffect, useRef, useState } from 'react';
import { Check, ChevronDown, Download, Github, Menu, Palette, X } from 'lucide-react';
import { useTheme } from '../context/ThemeContext';
import { NAV_ITEMS, SITE_LINKS } from '../data/siteContent';

interface HeaderProps {
  onNotify: (text: string) => void;
}

export function Header({ onNotify }: HeaderProps) {
  const { theme, themes, setThemeById } = useTheme();
  const [themeOpen, setThemeOpen] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);

  const themeBtnRef = useRef<HTMLButtonElement>(null);
  const themeMenuRef = useRef<HTMLDivElement>(null);
  const themeItemRefs = useRef<(HTMLButtonElement | null)[]>([]);
  const mobileBtnRef = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    if (!themeOpen) return;
    const activeIdx = Math.max(
      0,
      themes.findIndex((t) => t.id === theme.id)
    );
    themeItemRefs.current[activeIdx]?.focus();

    const onPointerDown = (e: MouseEvent) => {
      if (
        themeMenuRef.current &&
        !themeMenuRef.current.contains(e.target as Node) &&
        themeBtnRef.current &&
        !themeBtnRef.current.contains(e.target as Node)
      ) {
        setThemeOpen(false);
      }
    };
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        setThemeOpen(false);
        themeBtnRef.current?.focus();
      }
    };
    document.addEventListener('mousedown', onPointerDown);
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.removeEventListener('mousedown', onPointerDown);
      document.removeEventListener('keydown', onKeyDown);
    };
  }, [themeOpen, themes, theme.id]);

  useEffect(() => {
    if (!mobileOpen) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        setMobileOpen(false);
        mobileBtnRef.current?.focus();
      }
    };
    document.addEventListener('keydown', onKeyDown);
    return () => document.removeEventListener('keydown', onKeyDown);
  }, [mobileOpen]);

  const handleSelectTheme = (
    id: string,
    displayName: string,
    ev: React.MouseEvent<HTMLButtonElement>
  ) => {
    const rect = ev.currentTarget.getBoundingClientRect();
    setThemeById(id, {
      x: rect.left + rect.width / 2,
      y: rect.top + rect.height / 2,
    });
    setThemeOpen(false);
    themeBtnRef.current?.focus();
    onNotify(`Тема ThemeWave: ${displayName}`);
  };

  const handleThemeMenuKeyDown = (idx: number, e: React.KeyboardEvent<HTMLButtonElement>) => {
    const count = themes.length;
    if (e.key === 'ArrowDown') {
      e.preventDefault();
      themeItemRefs.current[(idx + 1) % count]?.focus();
    } else if (e.key === 'ArrowUp') {
      e.preventDefault();
      themeItemRefs.current[(idx - 1 + count) % count]?.focus();
    } else if (e.key === 'Home') {
      e.preventDefault();
      themeItemRefs.current[0]?.focus();
    } else if (e.key === 'End') {
      e.preventDefault();
      themeItemRefs.current[count - 1]?.focus();
    } else if (e.key === 'Tab') {
      setThemeOpen(false);
    }
  };

  return (
    <>
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:fixed focus:top-3 focus:left-3 focus:z-50 focus:rounded-lg focus:bg-[#EFEFF7] focus:px-4 focus:py-2.5 focus:text-sm focus:font-semibold focus:text-[#090A10]"
      >
        Перейти к основному содержимому
      </a>

      <header className="sticky top-0 z-30 border-b border-white/8 bg-[#090A10]/85 backdrop-blur-xl">
        <div className="mx-auto flex h-16 max-w-7xl min-w-0 items-center justify-between gap-2 px-4 sm:gap-3 sm:px-6 lg:px-8">
          <a
            href="#preview"
            className="group flex min-w-0 items-center gap-2 rounded-lg py-1 pr-1 transition-opacity hover:opacity-95 sm:shrink-0 sm:gap-2.5 sm:pr-2"
          >
            <span
              className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl border border-white/12 p-1.5"
              style={{
                background:
                  'linear-gradient(135deg, color-mix(in srgb, var(--gradient-a) 26%, #171A28), color-mix(in srgb, var(--gradient-b) 22%, #11131E))',
              }}
            >
              <img
                src="./assets/kimiko-logo.svg"
                alt=""
                width={22}
                height={23}
                fetchPriority="high"
                className="h-[22px] w-[21px] object-contain"
              />
            </span>
            <span className="flex min-w-0 flex-col leading-none">
              <span
                translate="no"
                className="truncate font-display text-[13px] font-bold tracking-tight text-[#EFEFF7] sm:text-[15px]"
              >
                Kimiko Privacy
              </span>
              <span
                translate="no"
                className="mt-1 hidden truncate font-mono text-[11px] text-[#8E90A8] min-[420px]:block"
              >
                1.5-privacy · MC 1.21.11
              </span>
            </span>
          </a>

          <nav aria-label="Разделы сайта" className="hidden items-center gap-1 lg:flex">
            {NAV_ITEMS.map((item) => (
              <a
                key={item.href}
                href={item.href}
                className="rounded-lg px-3 py-2 text-[13px] font-medium text-[#B8B9CC] transition-colors hover:bg-white/6 hover:text-[#EFEFF7]"
              >
                {item.label}
              </a>
            ))}
          </nav>

          <div className="flex shrink-0 items-center gap-1.5 sm:gap-2">
            {/* ThemeWave Selector */}
            <div className="relative">
              <button
                ref={themeBtnRef}
                type="button"
                aria-expanded={themeOpen}
                aria-haspopup="menu"
                aria-label={`Выбрать палитру ThemeWave, текущая: ${theme.displayName}`}
                onClick={() => setThemeOpen((v) => !v)}
                onKeyDown={(e) => {
                  if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
                    e.preventDefault();
                    setThemeOpen(true);
                  }
                }}
                className="flex min-h-9 items-center gap-2 rounded-xl border border-white/10 bg-[#171A28] px-2.5 py-1.5 text-xs font-medium text-[#EFEFF7] transition-colors hover:border-white/20 hover:bg-[#1E2234] sm:px-3"
              >
                <span
                  aria-hidden="true"
                  className="h-3.5 w-3.5 shrink-0 rounded-full ring-1 ring-white/25"
                  style={{
                    background: `linear-gradient(135deg, ${theme.gradientA}, ${theme.gradientB})`,
                  }}
                />
                <Palette className="h-3.5 w-3.5 text-[#8E90A8] sm:hidden" aria-hidden="true" />
                <span className="hidden max-w-[110px] truncate sm:inline">{theme.displayName}</span>
                <ChevronDown
                  className={`h-3.5 w-3.5 text-[#8E90A8] transition-transform duration-150 ${
                    themeOpen ? 'rotate-180' : ''
                  }`}
                  aria-hidden="true"
                />
              </button>

              {themeOpen && (
                <div
                  ref={themeMenuRef}
                  role="menu"
                  aria-label="Палитры ThemeWave из Theme.java"
                  className="kimiko-panel absolute right-0 mt-2 w-64 max-w-[calc(100vw-2rem)] rounded-2xl p-2 shadow-2xl sm:w-72"
                  style={{ overscrollBehavior: 'contain' }}
                >
                  <div className="flex items-center justify-between border-b border-white/8 px-2.5 pt-1 pb-2">
                    <span className="text-xs font-semibold text-[#EFEFF7]">
                      Палитры <span translate="no">ThemeWave</span>
                    </span>
                    <span translate="no" className="font-mono text-[11px] text-[#8E90A8]">
                      Theme.java (8)
                    </span>
                  </div>
                  <div className="mt-1.5 grid grid-cols-1 gap-1">
                    {themes.map((t, idx) => {
                      const active = t.id === theme.id;
                      return (
                        <button
                          key={t.id}
                          ref={(el) => {
                            themeItemRefs.current[idx] = el;
                          }}
                          type="button"
                          role="menuitemradio"
                          aria-checked={active}
                          tabIndex={active ? 0 : -1}
                          onKeyDown={(e) => handleThemeMenuKeyDown(idx, e)}
                          onClick={(ev) => handleSelectTheme(t.id, t.displayName, ev)}
                          className={`flex w-full items-center justify-between gap-3 rounded-xl px-2.5 py-2 text-left text-xs transition-colors ${
                            active
                              ? 'bg-white/10 text-[#EFEFF7]'
                              : 'text-[#B8B9CC] hover:bg-white/6 hover:text-[#EFEFF7]'
                          }`}
                        >
                          <span className="flex min-w-0 items-center gap-2.5">
                            <span
                              aria-hidden="true"
                              className="h-4 w-7 shrink-0 rounded-md ring-1 ring-white/20"
                              style={{
                                background: `linear-gradient(135deg, ${t.gradientA}, ${t.gradientB})`,
                              }}
                            />
                            <span className="truncate font-medium">{t.displayName}</span>
                          </span>
                          <span className="flex shrink-0 items-center gap-1.5">
                            <span translate="no" className="font-mono text-[10px] text-[#8E90A8]">
                              {t.gradientA}
                            </span>
                            {active && (
                              <Check
                                className="h-3.5 w-3.5"
                                style={{ color: 'var(--accent-text)' }}
                                aria-hidden="true"
                              />
                            )}
                          </span>
                        </button>
                      );
                    })}
                  </div>
                </div>
              )}
            </div>

            <a
              href={SITE_LINKS.repo}
              target="_blank"
              rel="noopener noreferrer"
              aria-label="Репозиторий Kimiko Privacy на GitHub"
              className="hidden h-9 w-9 items-center justify-center rounded-xl border border-white/10 bg-[#171A28] text-[#B8B9CC] transition-colors hover:border-white/20 hover:text-[#EFEFF7] sm:flex"
            >
              <Github className="h-4 w-4" aria-hidden="true" />
            </a>

            <a
              href={SITE_LINKS.downloadJar}
              className="kimiko-cta hidden min-h-9 items-center gap-1.5 rounded-xl px-3.5 py-2 text-xs font-semibold sm:inline-flex"
            >
              <Download className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Скачать JAR</span>
            </a>

            <button
              ref={mobileBtnRef}
              type="button"
              aria-expanded={mobileOpen}
              aria-controls="mobile-nav-drawer"
              aria-label={mobileOpen ? 'Закрыть меню навигации' : 'Открыть меню навигации'}
              onClick={() => setMobileOpen((v) => !v)}
              className="flex h-9 w-9 items-center justify-center rounded-xl border border-white/10 bg-[#171A28] text-[#EFEFF7] transition-colors hover:border-white/20 lg:hidden"
            >
              {mobileOpen ? (
                <X className="h-4 w-4" aria-hidden="true" />
              ) : (
                <Menu className="h-4 w-4" aria-hidden="true" />
              )}
            </button>
          </div>
        </div>

        {/* Mobile navigation drawer */}
        {mobileOpen && (
          <div
            id="mobile-nav-drawer"
            className="border-t border-white/8 bg-[#11131E]/98 px-4 py-4 backdrop-blur-xl lg:hidden"
            style={{ overscrollBehavior: 'contain' }}
          >
            <nav aria-label="Мобильная навигация" className="grid grid-cols-2 gap-1.5">
              {NAV_ITEMS.map((item) => (
                <a
                  key={item.href}
                  href={item.href}
                  onClick={() => setMobileOpen(false)}
                  className="rounded-xl border border-white/6 bg-[#171A28] px-3.5 py-2.5 text-sm font-medium text-[#EFEFF7] transition-colors hover:border-white/15"
                >
                  {item.label}
                </a>
              ))}
            </nav>
            <div className="mt-3 flex flex-col gap-2">
              <a
                href={SITE_LINKS.downloadJar}
                onClick={() => setMobileOpen(false)}
                className="kimiko-cta flex min-h-11 w-full items-center justify-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold"
              >
                <Download className="h-4 w-4" aria-hidden="true" />
                <span>Скачать JAR v1.5.3</span>
              </a>
              <a
                href={SITE_LINKS.repo}
                target="_blank"
                rel="noopener noreferrer"
                onClick={() => setMobileOpen(false)}
                className="flex min-h-10 w-full items-center justify-center gap-2 rounded-xl border border-white/10 bg-[#171A28] px-4 py-2 text-xs font-medium text-[#EFEFF7]"
              >
                <Github className="h-4 w-4 text-[#B8B9CC]" aria-hidden="true" />
                <span>Репозиторий на GitHub</span>
              </a>
            </div>
          </div>
        )}
      </header>
    </>
  );
}
