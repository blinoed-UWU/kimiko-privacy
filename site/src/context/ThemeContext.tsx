import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import themesRaw from '../data/themes.json';
import type { KimikoTheme } from '../types';

export const THEMES: KimikoTheme[] = themesRaw as KimikoTheme[];
const STORAGE_KEY = 'kimiko-theme-id';

interface WaveOrigin {
  id: number;
  x: number;
  y: number;
  color: string;
}

interface ThemeContextValue {
  theme: KimikoTheme;
  themes: KimikoTheme[];
  setThemeById: (id: string, origin?: { x: number; y: number }) => void;
  cycleTheme: (origin?: { x: number; y: number }) => void;
  reducedMotion: boolean;
  wave: WaveOrigin | null;
}

const ThemeContext = createContext<ThemeContextValue | null>(null);

function applyThemeToRoot(theme: KimikoTheme) {
  const root = document.documentElement;
  root.style.setProperty('--accent', theme.accent);
  root.style.setProperty('--accent-bright', theme.accentBright);
  root.style.setProperty('--accent-soft', theme.accentSoft);
  root.style.setProperty('--accent-fill', theme.accentFill);
  root.style.setProperty('--gradient-a', theme.gradientA);
  root.style.setProperty('--gradient-b', theme.gradientB);
  root.style.setProperty('--accent-text', theme.accentText);
  root.style.setProperty('--cta-bg', theme.ctaBg);
  root.style.setProperty('--cta-ink', theme.ctaInk);
  root.dataset.kimikoTheme = theme.id;
}

export function ThemeProvider({ children }: { children: React.ReactNode }) {
  const [themeId, setThemeId] = useState<string>(() => {
    try {
      const saved = window.localStorage.getItem(STORAGE_KEY);
      if (saved && THEMES.some((t) => t.id === saved)) {
        return saved;
      }
    } catch {
      // Ignore storage access restrictions
    }
    return THEMES[0].id;
  });

  const [reducedMotion, setReducedMotion] = useState<boolean>(() => {
    if (typeof window === 'undefined' || !window.matchMedia) return false;
    return window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  });

  const [wave, setWave] = useState<WaveOrigin | null>(null);

  const theme = THEMES.find((t) => t.id === themeId) ?? THEMES[0];

  useEffect(() => {
    applyThemeToRoot(theme);
    try {
      window.localStorage.setItem(STORAGE_KEY, theme.id);
    } catch {
      // Ignore storage errors
    }
  }, [theme]);

  useEffect(() => {
    if (!window.matchMedia) return;
    const mq = window.matchMedia('(prefers-reduced-motion: reduce)');
    const onChange = (e: MediaQueryListEvent) => setReducedMotion(e.matches);
    mq.addEventListener('change', onChange);
    return () => mq.removeEventListener('change', onChange);
  }, []);

  const triggerWave = useCallback(
    (nextTheme: KimikoTheme, origin?: { x: number; y: number }) => {
      if (reducedMotion) return;
      const x = origin?.x ?? window.innerWidth * 0.72;
      const y = origin?.y ?? 36;
      const id = Date.now();
      setWave({ id, x, y, color: nextTheme.gradientA });
      window.setTimeout(() => {
        setWave((prev) => (prev && prev.id === id ? null : prev));
      }, 680);
    },
    [reducedMotion]
  );

  const setThemeById = useCallback(
    (id: string, origin?: { x: number; y: number }) => {
      const target = THEMES.find((t) => t.id === id);
      if (!target || target.id === themeId) return;
      setThemeId(target.id);
      triggerWave(target, origin);
    },
    [themeId, triggerWave]
  );

  const cycleTheme = useCallback(
    (origin?: { x: number; y: number }) => {
      const idx = THEMES.findIndex((t) => t.id === themeId);
      const next = THEMES[(idx + 1) % THEMES.length];
      setThemeId(next.id);
      triggerWave(next, origin);
    },
    [themeId, triggerWave]
  );

  return (
    <ThemeContext.Provider
      value={{ theme, themes: THEMES, setThemeById, cycleTheme, reducedMotion, wave }}
    >
      {children}
      {wave && !reducedMotion && (
        <div
          aria-hidden="true"
          className="pointer-events-none fixed inset-0 z-40 overflow-hidden"
        >
          <span
            key={wave.id}
            className="theme-wave-pulse fixed block h-[520px] w-[520px] rounded-full"
            style={{
              left: wave.x,
              top: wave.y,
              background: `radial-gradient(circle, ${wave.color}44 0%, ${wave.color}16 42%, transparent 70%)`,
            }}
          />
        </div>
      )}
    </ThemeContext.Provider>
  );
}

export function useTheme(): ThemeContextValue {
  const ctx = useContext(ThemeContext);
  if (!ctx) throw new Error('useTheme must be used inside ThemeProvider');
  return ctx;
}
