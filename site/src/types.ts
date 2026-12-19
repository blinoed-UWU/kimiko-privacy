export type ModuleCategory = 'Visuals' | 'Utils' | 'Interface';

export type CategoryFilter = 'all' | ModuleCategory | 'recode153';

export interface ModuleSetting {
  name: string;
  type: string;
  typeLabel: string;
  description?: string;
}

export interface ModModule {
  id: string;
  slug: string;
  className: string;
  name: string;
  description: string;
  category: ModuleCategory;
  recode153: boolean;
  settings: ModuleSetting[];
}

export interface KimikoTheme {
  id: string;
  displayName: string;
  rawIntA: number;
  rawIntB: number;
  accent: string;
  accentBright: string;
  accentSoft: string;
  accentFill: string;
  gradientA: string;
  gradientB: string;
  accentText: string;
  ctaBg: string;
  ctaInk: string;
}

export interface CardAtlasSpec {
  atlasWidth: number;
  atlasHeight: number;
  cardWidth: number;
  cardHeight: number;
  backX: number;
  backY: number;
  cols: number;
  rows: number;
  ranks: string[];
  suitSymbols: string[];
  suitNames: string[];
  source: string;
}

export type SandboxMode = 'target-bloom' | 'hand-shader' | 'scar-glass' | 'trow-pearl';

export interface ChangelogEntry {
  version: string;
  date: string;
  title: string;
  summary: string;
  highlights: string[];
}

export type InstallPlatform = 'launcher' | 'linux' | 'windows' | 'macos';
