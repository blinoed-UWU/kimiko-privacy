import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const SITE_DIR = path.resolve(__dirname, '..');
const REPO_ROOT = path.resolve(SITE_DIR, '..');
const SRC_JAVA = path.join(REPO_ROOT, 'src', 'main', 'java');
const SRC_RES = path.join(REPO_ROOT, 'src', 'main', 'resources');

const OUT_DATA_DIR = path.join(SITE_DIR, 'src', 'data');
const OUT_ASSETS_DIR = path.join(SITE_DIR, 'public', 'assets');

fs.mkdirSync(OUT_DATA_DIR, { recursive: true });
fs.mkdirSync(path.join(OUT_ASSETS_DIR, 'robot'), { recursive: true });
fs.mkdirSync(path.join(OUT_ASSETS_DIR, 'cards'), { recursive: true });

// ---------------------------------------------------------------------------
// 1. Parse ModuleManager.java and all registered module classes
// ---------------------------------------------------------------------------
const RECODE_153_CLASSES = new Set([
  'TrowPearlHelper',
  'Cards',
  'ShaderHands',
  'TargetESP',
  'GlassVapor',
  'Trails',
  'CustomPet',
  'Customization',
  'Party',
  'MediaPlayerModule',
  'VoiceControl',
  'ProjectileHelper',
  'PortalLive',
  'ItemScroller',
  'Profiler',
  'ShulkerPreview',
  'LyricsTextModule',
  'ModelCollapse',
  'KillEffect',
  'BrewViewer',
  'FuntimeHelper',
  'HolyWorldHelper',
  'AutoRespawn',
]);

function readText(filePath) {
  return fs.readFileSync(filePath, 'utf8');
}

function unescapeJavaString(raw) {
  return raw
    .replace(/\\"/g, '"')
    .replace(/\\n/g, ' ')
    .replace(/\\t/g, ' ')
    .replace(/\\\\/g, '\\')
    .replace(/\\u([0-9a-fA-F]{4})/g, (_, hex) => String.fromCharCode(parseInt(hex, 16)))
    .trim();
}

function normalizeCategory(rawCat, classFqcn) {
  const lower = (rawCat || '').toLowerCase();
  if (lower.includes('visual')) return 'Visuals';
  if (lower.includes('util')) return 'Utils';
  if (lower.includes('display') || lower.includes('interface')) return 'Interface';
  if (classFqcn.includes('.impl.Visuals.')) return 'Visuals';
  if (classFqcn.includes('.impl.Utils.')) return 'Utils';
  if (classFqcn.includes('.impl.Interface.')) return 'Interface';
  return 'Utils';
}

function extractSettings(javaSource) {
  const settingTypes = [
    'NumberSetting',
    'SliderSetting',
    'RangeSliderSetting',
    'ModeSetting',
    'MultiModeSetting',
    'BooleanSetting',
    'SelectSetting',
    'MultiSelectSetting',
    'ColorSetting',
    'BindSetting',
    'StringSetting',
    'TextSetting',
    'ButtonSetting',
    'PositionSettings',
  ];
  const regex = new RegExp(
    `new\\s+(?:[a-zA-Z0-9_.]+\\.)?(${settingTypes.join('|')})\\s*\\(\\s*"((?:[^"\\\\]|\\\\.)*)"(?:\\s*,\\s*"((?:[^"\\\\]|\\\\.)*)")?`,
    'g'
  );
  const seen = new Set();
  const settings = [];
  let m;
  while ((m = regex.exec(javaSource)) !== null) {
    const type = m[1];
    const name = unescapeJavaString(m[2]);
    const maybeDesc = m[3] ? unescapeJavaString(m[3]) : '';
    if (!name || seen.has(`${type}:${name}`)) continue;
    seen.add(`${type}:${name}`);
    const typeLabelMap = {
      NumberSetting: 'Число',
      SliderSetting: 'Ползунок',
      RangeSliderSetting: 'Диапазон',
      ModeSetting: 'Режим',
      MultiModeSetting: 'Режимы',
      BooleanSetting: 'Переключатель',
      SelectSetting: 'Выбор',
      MultiSelectSetting: 'Мультивыбор',
      ColorSetting: 'Цвет',
      BindSetting: 'Клавиша',
      StringSetting: 'Строка',
      TextSetting: 'Текст',
      ButtonSetting: 'Действие',
      PositionSettings: 'Позиция',
    };
    const isLikelyDescription =
      maybeDesc.length > 18 ||
      /[.!?]$/.test(maybeDesc) ||
      /\s/.test(maybeDesc);
    settings.push({
      name,
      type,
      typeLabel: typeLabelMap[type] || type,
      ...(isLikelyDescription && maybeDesc ? { description: maybeDesc } : {}),
    });
  }
  return settings;
}

function extractModules() {
  const mmPath = path.join(SRC_JAVA, 'rtx', 'kimiko', 'api', 'modules', 'ModuleManager.java');
  const mmSrc = readText(mmPath);

  // Build import map: SimpleName -> fqcn
  const importMap = new Map();
  const importRe = /^import\s+(rtx\.kimiko\.api\.modules\.impl\.[A-Za-z0-9_$.]+);/gm;
  let im;
  while ((im = importRe.exec(mmSrc)) !== null) {
    const fqcn = im[1];
    const simple = fqcn.split('.').pop();
    importMap.set(simple, fqcn);
  }

  // Extract the moduleArray initializer inside init()
  const arrayMatch = mmSrc.match(/new\s+Module\[\]\s*\{([\s\S]*?)\};/);
  if (!arrayMatch) {
    throw new Error('Could not find Module[] registration array in ModuleManager.java');
  }

  const newRe = /new\s+([A-Za-z0-9_.$]+)\s*\(\s*\)/g;
  const registeredClasses = [];
  let nm;
  while ((nm = newRe.exec(arrayMatch[1])) !== null) {
    const token = nm[1];
    const fqcn = token.includes('.') ? token : importMap.get(token);
    if (!fqcn) {
      throw new Error(`Unresolved module class token in ModuleManager.java: ${token}`);
    }
    registeredClasses.push(fqcn);
  }

  const modules = registeredClasses.map((fqcn, idx) => {
    const relPath = fqcn.replace(/\./g, path.sep) + '.java';
    const filePath = path.join(SRC_JAVA, relPath);
    if (!fs.existsSync(filePath)) {
      throw new Error(`Missing module source file: ${filePath}`);
    }
    const src = readText(filePath);
    const simpleName = fqcn.split('.').pop();

    // Match super("Name", "Description", Category.XXX) or super("Name", "Description")
    const superMatch = src.match(
      /super\(\s*"((?:[^"\\]|\\.)*)"\s*,\s*"((?:[^"\\]|\\.)*)"(?:\s*,\s*Category\.([A-Z_]+))?\s*\)/
    );
    if (!superMatch) {
      throw new Error(`Could not parse super(...) in ${relPath}`);
    }

    const name = unescapeJavaString(superMatch[1]);
    const description = unescapeJavaString(superMatch[2]);
    const category = normalizeCategory(superMatch[3], fqcn);
    const settings = extractSettings(src);
    const featureMatch = src.match(/@Feature\s*\(\s*value\s*=\s*\{\s*"([^"]+)"\s*\}\s*\)/);
    const slug = featureMatch
      ? featureMatch[1]
      : simpleName
          .replace(/Module$/, '')
          .replace(/([a-z0-9])([A-Z])/g, '$1-$2')
          .toLowerCase();

    return {
      id: `${slug}-${idx + 1}`,
      slug,
      className: simpleName,
      name,
      description,
      category,
      recode153: RECODE_153_CLASSES.has(simpleName),
      settings,
    };
  });

  return modules;
}

// ---------------------------------------------------------------------------
// 2. Parse Theme.java -> 8 signature themes with exact hexes & WCAG contrast
// ---------------------------------------------------------------------------
function intToHex24(n) {
  return '#' + (((n >>> 0) & 0xffffff).toString(16).padStart(6, '0')).toUpperCase();
}

function hexToRgb(hex) {
  const clean = hex.replace('#', '');
  return {
    r: parseInt(clean.slice(0, 2), 16),
    g: parseInt(clean.slice(2, 4), 16),
    b: parseInt(clean.slice(4, 6), 16),
  };
}

function rgbToHex(r, g, b) {
  const c = (v) => Math.max(0, Math.min(255, Math.round(v))).toString(16).padStart(2, '0');
  return `#${c(r)}${c(g)}${c(b)}`.toUpperCase();
}

function rgbToHsb(r, g, b) {
  const rf = r / 255;
  const gf = g / 255;
  const bf = b / 255;
  const max = Math.max(rf, gf, bf);
  const min = Math.min(rf, gf, bf);
  const d = max - min;
  let h = 0;
  if (d !== 0) {
    if (max === rf) h = ((gf - bf) / d) % 6;
    else if (max === gf) h = (bf - rf) / d + 2;
    else h = (rf - gf) / d + 4;
    h /= 6;
    if (h < 0) h += 1;
  }
  const s = max === 0 ? 0 : d / max;
  const v = max;
  return [h, s, v];
}

function hsbToRgb(h, s, v) {
  const i = Math.floor(h * 6);
  const f = h * 6 - i;
  const p = v * (1 - s);
  const q = v * (1 - f * s);
  const t = v * (1 - (1 - f) * s);
  let r, g, b;
  switch (i % 6) {
    case 0: [r, g, b] = [v, t, p]; break;
    case 1: [r, g, b] = [q, v, p]; break;
    case 2: [r, g, b] = [p, v, t]; break;
    case 3: [r, g, b] = [p, q, v]; break;
    case 4: [r, g, b] = [t, p, v]; break;
    default: [r, g, b] = [v, p, q]; break;
  }
  return { r: Math.round(r * 255), g: Math.round(g * 255), b: Math.round(b * 255) };
}

function clamp01(v) {
  return Math.max(0, Math.min(1, v));
}

// Mirrors ThemeKt.java exactly
function themeLighten(hex, satMul, valMul, valAdd) {
  const { r, g, b } = hexToRgb(hex);
  const [h, s, v] = rgbToHsb(r, g, b);
  const out = hsbToRgb(h, clamp01(s * satMul), clamp01(v * valMul + valAdd));
  return rgbToHex(out.r, out.g, out.b);
}

function themeDarken(hex, satMul, valMul) {
  const { r, g, b } = hexToRgb(hex);
  const [h, s, v] = rgbToHsb(r, g, b);
  const out = hsbToRgb(h, clamp01(s * satMul), clamp01(v * valMul));
  return rgbToHex(out.r, out.g, out.b);
}

function relLuminance(hex) {
  const { r, g, b } = hexToRgb(hex);
  const lin = (c) => {
    const s = c / 255;
    return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
  };
  return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b);
}

function contrastRatio(hex1, hex2) {
  const l1 = relLuminance(hex1);
  const l2 = relLuminance(hex2);
  const hi = Math.max(l1, l2);
  const lo = Math.min(l1, l2);
  return (hi + 0.05) / (lo + 0.05);
}

function ensureAccessibleOnDark(hex, bgHex = '#171A28', minRatio = 5.2) {
  if (contrastRatio(hex, bgHex) >= minRatio) return hex;
  const { r, g, b } = hexToRgb(hex);
  for (let step = 1; step <= 40; step++) {
    const t = step / 40;
    const cand = rgbToHex(
      r + (245 - r) * t,
      g + (247 - g) * t,
      b + (255 - b) * t
    );
    if (contrastRatio(cand, bgHex) >= minRatio) return cand;
  }
  return '#EFEFF7';
}

function mixHex(hexA, hexB, weightB) {
  const a = hexToRgb(hexA);
  const b = hexToRgb(hexB);
  const weightA = 1 - weightB;
  return rgbToHex(
    a.r * weightA + b.r * weightB,
    a.g * weightA + b.g * weightB,
    a.b * weightA + b.b * weightB
  );
}

function minGradientContrast(ctaBg, gradientBHex, inkHex) {
  const stop0 = ctaBg;
  const stop50 = mixHex(ctaBg, gradientBHex, 0.11);
  const stop100 = mixHex(ctaBg, gradientBHex, 0.22);
  return Math.min(
    contrastRatio(stop0, inkHex),
    contrastRatio(stop50, inkHex),
    contrastRatio(stop100, inkHex)
  );
}

function ensureCtaFillAndInk(accentHex, gradientBHex) {
  // Ensure BOTH 0% (ctaBg) and 100% (color-mix 78% ctaBg + 22% gradientB) stops
  // achieve >= 5.0:1 contrast against ctaInk on .kimiko-cta buttons/links.
  const darkInk = '#090A10';
  const lightInk = '#FFFFFF';
  const cDark = minGradientContrast(accentHex, gradientBHex, darkInk);
  const cLight = minGradientContrast(accentHex, gradientBHex, lightInk);
  if (Math.max(cDark, cLight) >= 5.0) {
    return {
      ctaBg: accentHex,
      ctaInk: cDark >= cLight ? darkInk : lightInk,
    };
  }
  // Nudge toward lighter hue tint (for darkInk) until every gradient stop is >= 5.0:1
  const { r, g, b } = hexToRgb(accentHex);
  for (let step = 1; step <= 60; step++) {
    const t = step / 60;
    const cand = rgbToHex(
      r + (255 - r) * t,
      g + (255 - g) * t,
      b + (255 - b) * t
    );
    if (minGradientContrast(cand, gradientBHex, darkInk) >= 5.0) {
      return { ctaBg: cand, ctaInk: darkInk };
    }
  }
  return { ctaBg: '#EFEFF7', ctaInk: darkInk };
}

function extractThemes() {
  const themePath = path.join(SRC_JAVA, 'rtx', 'kimiko', 'api', 'ui', 'theme', 'Theme.java');
  const src = readText(themePath);

  const wantedIds = [
    'KIMIKO',
    'BLUEPINK',
    'BLUEGREEN',
    'EMERALD',
    'SUNSET',
    'NEON',
    'ICE',
    'BLOODY',
  ];

  const found = new Map();
  const enumRe = /([A-Z0-9_]+)\s*\(\s*"([^"]+)"\s*,\s*new\s+int\[\]\s*\{([^}]+)\}\s*\)/g;
  let m;
  while ((m = enumRe.exec(src)) !== null) {
    const id = m[1];
    const displayName = m[2];
    const nums = m[3]
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean)
      .map((s) => (s.startsWith('0x') || s.startsWith('0X') ? parseInt(s, 16) : parseInt(s, 10)));
    found.set(id, { id, displayName, rawNums: nums });
  }

  return wantedIds.map((id) => {
    const entry = found.get(id);
    if (!entry) throw new Error(`Theme ${id} not found in Theme.java`);
    const gradientA = intToHex24(entry.rawNums[0]);
    const gradientB = intToHex24(entry.rawNums[entry.rawNums.length - 1]);
    const accent = gradientA;
    const accentBright = themeLighten(accent, 0.65, 1.15, 0.1);
    const accentSoft = themeLighten(accent, 0.45, 1.25, 0.15);
    const accentFill = themeDarken(accent, 1.05, 0.78);
    const accentText = ensureAccessibleOnDark(accentBright, '#171A28', 5.2);
    const { ctaBg, ctaInk } = ensureCtaFillAndInk(accent, gradientB);

    return {
      id: entry.id,
      displayName: entry.displayName,
      rawIntA: entry.rawNums[0],
      rawIntB: entry.rawNums[entry.rawNums.length - 1],
      accent,
      accentBright,
      accentSoft,
      accentFill,
      gradientA,
      gradientB,
      accentText,
      ctaBg,
      ctaInk,
    };
  });
}

// ---------------------------------------------------------------------------
// 3. Parse Card.java -> exact atlas UV grid
// ---------------------------------------------------------------------------
function extractCardAtlas() {
  const cardPath = path.join(SRC_JAVA, 'rtx', 'kimiko', 'api', 'cards', 'Card.java');
  const src = readText(cardPath);

  const readFloat = (name) => {
    const m = src.match(new RegExp(`${name}\\s*=\\s*([0-9.]+)f`));
    if (!m) throw new Error(`Could not read float constant ${name} from Card.java`);
    return parseFloat(m[1]);
  };

  const atlasWidth = readFloat('AW');
  const atlasHeight = readFloat('AH');
  const cardWidth = readFloat('CW');
  const cardHeight = readFloat('CH');
  const backX = readFloat('BACK_X');

  const ranksMatch = src.match(/new String\[\]\{"6"[^}]+\}/);
  const suitsMatch = src.match(/new String\[\]\{"\\u2665"[^}]+\}/);
  const suitNamesMatch = src.match(/new String\[\]\{"черви"[^}]+\}/);

  if (!ranksMatch || !suitsMatch || !suitNamesMatch) {
    throw new Error('Could not extract rank/suit arrays from Card.java');
  }

  const parseArr = (txt) =>
    Array.from(txt.matchAll(/"((?:[^"\\]|\\.)*)"/g)).map((m) => unescapeJavaString(m[1]));

  return {
    atlasWidth,
    atlasHeight,
    cardWidth,
    cardHeight,
    backX,
    backY: 0,
    cols: 9,
    rows: 4,
    ranks: parseArr(ranksMatch[0]),
    suitSymbols: parseArr(suitsMatch[0]),
    suitNames: parseArr(suitNamesMatch[0]),
    source: 'rtx.kimiko.api.cards.Card',
  };
}

// ---------------------------------------------------------------------------
// 4. Copy authentic game assets
// ---------------------------------------------------------------------------
function copyAssets() {
  const copies = [
    [
      path.join(SRC_RES, 'assets', 'kimiko', 'fonts', 'ico', 'Frame 2.svg'),
      path.join(OUT_ASSETS_DIR, 'kimiko-logo.svg'),
    ],
    [
      path.join(SRC_RES, 'assets', 'kimiko', 'textures', 'cards', 'atlas.png'),
      path.join(OUT_ASSETS_DIR, 'cards', 'atlas.png'),
    ],
    [
      path.join(SRC_RES, 'assets', 'kimiko', 'textures', 'targetesp', 'target_circle.png'),
      path.join(OUT_ASSETS_DIR, 'target_circle.png'),
    ],
    [
      path.join(SRC_RES, 'assets', 'kimiko', 'textures', 'features', 'pearl', 'pearl-mark.png'),
      path.join(OUT_ASSETS_DIR, 'pearl-mark.png'),
    ],
  ];

  for (let i = 1; i <= 9; i++) {
    copies.push([
      path.join(SRC_RES, 'assets', 'kimiko', 'textures', 'entity', 'robot', `type_${i}.png`),
      path.join(OUT_ASSETS_DIR, 'robot', `type_${i}.png`),
    ]);
  }

  for (const [from, to] of copies) {
    if (!fs.existsSync(from)) {
      throw new Error(`Missing source asset: ${from}`);
    }
    fs.copyFileSync(from, to);
  }

  return copies.length;
}

// ---------------------------------------------------------------------------
// Run all steps
// ---------------------------------------------------------------------------
const modules = extractModules();
const themes = extractThemes();
const cardAtlas = extractCardAtlas();
const copiedAssets = copyAssets();

fs.writeFileSync(
  path.join(OUT_DATA_DIR, 'modules.json'),
  JSON.stringify(modules, null, 2) + '\n',
  'utf8'
);
fs.writeFileSync(
  path.join(OUT_DATA_DIR, 'themes.json'),
  JSON.stringify(themes, null, 2) + '\n',
  'utf8'
);
fs.writeFileSync(
  path.join(OUT_DATA_DIR, 'card-atlas.json'),
  JSON.stringify(cardAtlas, null, 2) + '\n',
  'utf8'
);

const byCat = modules.reduce((acc, m) => {
  acc[m.category] = (acc[m.category] || 0) + 1;
  return acc;
}, {});

console.log(`Extracted ${modules.length} modules:`, byCat);
console.log(`Recode 1.5.3 highlighted modules: ${modules.filter((m) => m.recode153).length}`);
console.log(`Extracted ${themes.length} signature themes:`);
for (const t of themes) {
  const stopEnd = mixHex(t.ctaBg, t.gradientB, 0.22);
  const c0 = contrastRatio(t.ctaBg, t.ctaInk);
  const c1 = contrastRatio(stopEnd, t.ctaInk);
  if (Math.min(c0, c1) < 5.0) {
    throw new Error(`CTA contrast below 5.0:1 for theme ${t.id}: start=${c0.toFixed(2)}, end=${c1.toFixed(2)}`);
  }
  console.log(
    `  ${t.id.padEnd(10)} ${t.displayName.padEnd(16)} A=${t.gradientA} B=${t.gradientB} text=${t.accentText} (${contrastRatio(t.accentText, '#171A28').toFixed(2)}:1) cta=${t.ctaBg}->${stopEnd}/${t.ctaInk} (${c0.toFixed(2)}:1..${c1.toFixed(2)}:1)`
  );
}
console.log(
  `Card atlas: ${cardAtlas.atlasWidth}x${cardAtlas.atlasHeight}, card=${cardAtlas.cardWidth}x${cardAtlas.cardHeight}, backX=${cardAtlas.backX}, suits=${cardAtlas.suitNames.join(', ')}`
);
console.log(`Copied ${copiedAssets} authentic assets into site/public/assets/`);
