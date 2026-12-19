import { useCallback, useEffect, useRef, useState } from 'react';
import {
  Check,
  Copy,
  Crosshair,
  Download,
  Github,
  Layers,
  Pause,
  Play,
  Sparkles,
  Target,
} from 'lucide-react';
import { useTheme } from '../context/ThemeContext';
import { BUILD_META, FACTUAL_METRICS, SITE_LINKS } from '../data/siteContent';
import type { SandboxMode } from '../types';

interface HeroSandboxProps {
  onNotify: (text: string) => void;
}

interface ClickGuiToggle {
  id: 'shaderHands' | 'targetEsp' | 'trowPearl' | 'scarGlass' | 'lyricsText';
  name: string;
  category: string;
  modeLink?: SandboxMode;
}

const CLICKGUI_TOGGLES: ClickGuiToggle[] = [
  { id: 'targetEsp', name: 'Target ESP', category: 'Visuals', modeLink: 'target-bloom' },
  { id: 'shaderHands', name: 'Shader Hands', category: 'Visuals', modeLink: 'hand-shader' },
  { id: 'scarGlass', name: 'Scar Glass', category: 'Post-FX', modeLink: 'scar-glass' },
  { id: 'trowPearl', name: 'Trow Pearl Helper', category: 'Utils', modeLink: 'trow-pearl' },
  { id: 'lyricsText', name: 'Lyrics Text', category: 'Visuals' },
];

const SANDBOX_MODES: {
  id: SandboxMode;
  label: string;
  shortLabel: string;
  shaderTag: string;
  icon: typeof Target;
}[] = [
  {
    id: 'target-bloom',
    label: 'TargetCircle Bloom',
    shortLabel: 'TargetCircle',
    shaderTag: 'Dual Kawase Bloom · target_circle.png',
    icon: Target,
  },
  {
    id: 'hand-shader',
    label: 'HandShader Contour',
    shortLabel: 'HandShader',
    shaderTag: 'HandShaderProgram · Fresnel GLSL 150',
    icon: Sparkles,
  },
  {
    id: 'scar-glass',
    label: 'ScarGlass Fracture',
    shortLabel: 'ScarGlass',
    shaderTag: 'ScarGlassRenderer · Рефракция осколков',
    icon: Layers,
  },
  {
    id: 'trow-pearl',
    label: 'TrowPearl 1.21.11',
    shortLabel: 'TrowPearl',
    shaderTag: 'applyGravity -> applyDrag -> move · v0=1.5',
    icon: Crosshair,
  },
];

// Exact discrete MC 1.21.11 ThrownEntity.tick() ballistics ported from TrowPearlHelper.java
const PEARL_V0 = 1.5;
const PEARL_GRAVITY = 0.03;
const PEARL_DRAG = 0.99;

interface PearlSolution {
  pitchRad: number;
  pitchDeg: number;
  ticks: number;
  points: { x: number; y: number }[];
  reachable: boolean;
}

function solvePearlPitch(dx: number, dy: number): PearlSolution {
  if (dx < 0.5) {
    return { pitchRad: 0, pitchDeg: 0, ticks: 1, points: [{ x: 0, y: 0 }], reachable: false };
  }
  const oneMinusDrag = 1 - PEARL_DRAG;
  const gravityOverDrag = (PEARL_GRAVITY * PEARL_DRAG) / oneMinusDrag;
  const dxSq = dx * dx;

  let prevT = 0;
  let powK = 1;
  let lo = -1;
  let hi = -1;

  for (let t = 1; t <= 160; t++) {
    powK *= PEARL_DRAG;
    const s = (PEARL_DRAG * (1 - powK)) / oneMinusDrag;
    const yReq = dy + gravityOverDrag * (t - s);
    const maxR = PEARL_V0 * s;
    const f = dxSq + yReq * yReq - maxR * maxR;
    if (f <= 0) {
      lo = prevT;
      hi = t;
      break;
    }
    prevT = t;
  }

  if (hi < 0) {
    return { pitchRad: 0.72, pitchDeg: 41.2, ticks: 0, points: [{ x: 0, y: 0 }], reachable: false };
  }

  for (let i = 0; i < 24; i++) {
    const mid = (lo + hi) * 0.5;
    const s = (PEARL_DRAG * (1 - Math.pow(PEARL_DRAG, mid))) / oneMinusDrag;
    const yReq = dy + gravityOverDrag * (mid - s);
    const maxR = PEARL_V0 * s;
    const f = dxSq + yReq * yReq - maxR * maxR;
    if (f <= 0) hi = mid;
    else lo = mid;
  }

  const tSol = (lo + hi) * 0.5;
  const sSol = (PEARL_DRAG * (1 - Math.pow(PEARL_DRAG, tSol))) / oneMinusDrag;
  const ySol = dy + gravityOverDrag * (tSol - sSol);
  const pitchRad = Math.atan2(ySol, dx);

  // Simulate exact MC 1.21.11 tick loop: applyGravity -> applyDrag -> move
  let px = 0;
  let py = 0;
  let vx = PEARL_V0 * Math.cos(pitchRad);
  let vy = PEARL_V0 * Math.sin(pitchRad);
  const points: { x: number; y: number }[] = [{ x: 0, y: 0 }];
  const maxSteps = Math.min(160, Math.ceil(tSol) + 1);
  for (let step = 0; step < maxSteps; step++) {
    vy = (vy - PEARL_GRAVITY) * PEARL_DRAG;
    vx = vx * PEARL_DRAG;
    px += vx;
    py += vy;
    points.push({ x: px, y: py });
  }

  return {
    pitchRad,
    pitchDeg: (pitchRad * 180) / Math.PI,
    ticks: Math.round(tSol),
    points,
    reachable: true,
  };
}

function hexToRgbTuple(hex: string): [number, number, number] {
  const clean = hex.replace('#', '');
  return [
    parseInt(clean.slice(0, 2), 16) || 138,
    parseInt(clean.slice(2, 4), 16) || 147,
    parseInt(clean.slice(4, 6), 16) || 243,
  ];
}

export function HeroSandbox({ onNotify }: HeroSandboxProps) {
  const { theme, reducedMotion } = useTheme();
  const [shaCopied, setShaCopied] = useState(false);
  const [mode, setMode] = useState<SandboxMode>('target-bloom');
  const [paused, setPaused] = useState<boolean>(() => reducedMotion);
  const [toggles, setToggles] = useState<Record<ClickGuiToggle['id'], boolean>>({
    targetEsp: true,
    shaderHands: true,
    scarGlass: true,
    trowPearl: true,
    lyricsText: true,
  });

  // Pointer position normalized 0..1 inside Canvas (interactive for ScarGlass, HandShader, TrowPearl)
  const pointerRef = useRef({ x: 0.72, y: 0.44, active: false });
  const [pearlTarget, setPearlTarget] = useState({ dist: 34, height: 6 });

  const canvasRef = useRef<HTMLCanvasElement>(null);
  const modeTabRefs = useRef<(HTMLButtonElement | null)[]>([]);
  const targetImgRef = useRef<HTMLImageElement | null>(null);
  const pearlImgRef = useRef<HTMLImageElement | null>(null);
  const [assetsReady, setAssetsReady] = useState(0);

  // Sync automatic pause with system prefers-reduced-motion preference
  useEffect(() => {
    if (reducedMotion) {
      setPaused(true);
    }
  }, [reducedMotion]);

  // Preload authentic PNG textures for Canvas rendering
  useEffect(() => {
    let alive = true;
    const loadImg = (src: string, assign: (img: HTMLImageElement) => void) => {
      const img = new Image();
      img.onload = () => {
        if (!alive) return;
        assign(img);
        setAssetsReady((n) => n + 1);
      };
      img.src = src;
    };
    loadImg('./assets/target_circle.png', (img) => {
      targetImgRef.current = img;
    });
    loadImg('./assets/pearl-mark.png', (img) => {
      pearlImgRef.current = img;
    });
    return () => {
      alive = false;
    };
  }, []);

  const copySha = useCallback(async () => {
    try {
      await navigator.clipboard.writeText(BUILD_META.sha256);
      setShaCopied(true);
      onNotify('SHA-256 скопирован в буфер обмена');
      window.setTimeout(() => setShaCopied(false), 2200);
    } catch {
      onNotify('Скопируйте SHA-256 вручную из поля');
    }
  }, [onNotify]);

  const handleToggleModule = (item: ClickGuiToggle) => {
    setToggles((prev) => {
      const next = !prev[item.id];
      if (next && item.modeLink) {
        setMode(item.modeLink);
      }
      return { ...prev, [item.id]: next };
    });
  };

  // Main Canvas renderer supporting all 4 authentic Kimiko visual modes
  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    let rafId = 0;
    let time = 1.65; // Start at an aesthetically composed frame even when paused
    let lastTs = performance.now();

    const [rA, gA, bA] = hexToRgbTuple(theme.gradientA);
    const [rB, gB, bB] = hexToRgbTuple(theme.gradientB);

    const drawFrame = (nowSec: number) => {
      const rect = canvas.getBoundingClientRect();
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      const width = Math.max(280, Math.floor(rect.width));
      const height = Math.max(220, Math.floor(rect.height));

      if (canvas.width !== Math.floor(width * dpr) || canvas.height !== Math.floor(height * dpr)) {
        canvas.width = Math.floor(width * dpr);
        canvas.height = Math.floor(height * dpr);
      }

      ctx.save();
      ctx.scale(dpr, dpr);

      // Deep Blaze3D viewport backdrop
      const bgGrad = ctx.createRadialGradient(
        width * 0.52,
        height * 0.45,
        12,
        width * 0.5,
        height * 0.5,
        width * 0.72
      );
      bgGrad.addColorStop(0, `rgba(${rA}, ${gA}, ${bA}, 0.16)`);
      bgGrad.addColorStop(0.55, '#0D0F19');
      bgGrad.addColorStop(1, '#08090F');
      ctx.fillStyle = bgGrad;
      ctx.fillRect(0, 0, width, height);

      // Perspective horizon grid
      ctx.strokeStyle = 'rgba(255, 255, 255, 0.045)';
      ctx.lineWidth = 1;
      const horizonY = height * 0.62;
      for (let i = 0; i <= 6; i++) {
        const y = horizonY + Math.pow(i / 6, 1.55) * (height - horizonY);
        ctx.beginPath();
        ctx.moveTo(0, y);
        ctx.lineTo(width, y);
        ctx.stroke();
      }
      for (let i = -5; i <= 5; i++) {
        const topX = width * 0.5 + i * 24;
        const botX = width * 0.5 + i * 96;
        ctx.beginPath();
        ctx.moveTo(topX, horizonY);
        ctx.lineTo(botX, height);
        ctx.stroke();
      }

      const ptr = pointerRef.current;

      if (mode === 'target-bloom') {
        const cx = width * 0.5 + (ptr.x - 0.5) * 28;
        const cy = height * 0.48 + (ptr.y - 0.5) * 18;
        const baseR = Math.min(width, height) * 0.27;

        // Dual Kawase Bloom passes
        if (toggles.targetEsp) {
          for (let pass = 3; pass >= 1; pass--) {
            const rad = baseR * (1 + pass * 0.28);
            const bloom = ctx.createRadialGradient(cx, cy, baseR * 0.25, cx, cy, rad);
            bloom.addColorStop(0, `rgba(${rA}, ${gA}, ${bA}, ${0.22 / pass})`);
            bloom.addColorStop(0.55, `rgba(${rB}, ${gB}, ${bB}, ${0.14 / pass})`);
            bloom.addColorStop(1, 'rgba(0,0,0,0)');
            ctx.fillStyle = bloom;
            ctx.beginPath();
            ctx.arc(cx, cy, rad, 0, Math.PI * 2);
            ctx.fill();
          }

          // Stylized entity silhouette inside ring
          ctx.save();
          ctx.translate(cx, cy);
          const bob = Math.sin(nowSec * 2.1) * 4;
          ctx.fillStyle = 'rgba(239, 239, 247, 0.08)';
          ctx.strokeStyle = `rgba(${rA}, ${gA}, ${bA}, 0.45)`;
          ctx.lineWidth = 1.25;
          // Head + torso wireframe prism
          ctx.beginPath();
          ctx.roundRect(-14, -40 + bob, 28, 28, 4);
          ctx.roundRect(-18, -8 + bob, 36, 46, 5);
          ctx.fill();
          ctx.stroke();
          ctx.restore();

          // Real target_circle.png tinted and rotated in 2.5D orbit
          ctx.save();
          ctx.translate(cx, cy + 4);
          ctx.scale(1, 0.56);
          ctx.rotate(nowSec * 0.9);
          const img = targetImgRef.current;
          const ringSize = baseR * 2.15;
          if (img) {
            ctx.globalCompositeOperation = 'screen';
            ctx.drawImage(img, -ringSize / 2, -ringSize / 2, ringSize, ringSize);
            ctx.globalCompositeOperation = 'source-over';
          }
          // Crisp theme-gradient ring overlay
          const ringGrad = ctx.createLinearGradient(-baseR, -baseR, baseR, baseR);
          ringGrad.addColorStop(0, theme.gradientA);
          ringGrad.addColorStop(1, theme.gradientB);
          ctx.strokeStyle = ringGrad;
          ctx.lineWidth = 3;
          ctx.beginPath();
          ctx.arc(0, 0, baseR * 0.94, 0, Math.PI * 2);
          ctx.stroke();

          ctx.setLineDash([12, 10]);
          ctx.strokeStyle = `rgba(${rB}, ${gB}, ${bB}, 0.8)`;
          ctx.lineWidth = 1.6;
          ctx.beginPath();
          ctx.arc(0, 0, baseR * 1.14, -nowSec * 1.4, -nowSec * 1.4 + Math.PI * 2);
          ctx.stroke();
          ctx.setLineDash([]);
          ctx.restore();

          // Floating vertical scan ring
          const scanY = cy + Math.sin(nowSec * 2.4) * 34;
          ctx.save();
          ctx.translate(cx, scanY);
          ctx.scale(1, 0.32);
          ctx.strokeStyle = `rgba(${rA}, ${gA}, ${bA}, 0.85)`;
          ctx.lineWidth = 2;
          ctx.beginPath();
          ctx.arc(0, 0, baseR * 0.72, 0, Math.PI * 2);
          ctx.stroke();
          ctx.restore();
        } else {
          ctx.fillStyle = '#8E90A8';
          ctx.font = '500 12px "JetBrains Mono", monospace';
          ctx.textAlign = 'center';
          ctx.fillText('Target ESP выключен в ClickGUI', cx, cy);
        }
      } else if (mode === 'hand-shader') {
        const tiltX = (ptr.x - 0.5) * 18;
        const tiltY = (ptr.y - 0.5) * 14;
        const ox = width * 0.63 + tiltX;
        const oy = height * 0.6 + tiltY;

        if (toggles.shaderHands) {
          // Fresnel volumetric hand + sword contour silhouette
          ctx.save();
          ctx.translate(ox, oy);
          ctx.rotate(-0.36 + Math.sin(nowSec * 1.4) * 0.04);

          // Outer glow aura
          ctx.shadowColor = theme.gradientA;
          ctx.shadowBlur = 26;

          const bladeGrad = ctx.createLinearGradient(-40, -130, 50, 70);
          bladeGrad.addColorStop(0, `rgba(${rA}, ${gA}, ${bA}, 0.28)`);
          bladeGrad.addColorStop(0.5, `rgba(${rB}, ${gB}, ${bB}, 0.14)`);
          bladeGrad.addColorStop(1, `rgba(${rA}, ${gA}, ${bA}, 0.34)`);

          // Stylized blade path
          const drawBlade = () => {
            ctx.beginPath();
            ctx.moveTo(0, -124);
            ctx.lineTo(16, -98);
            ctx.lineTo(13, 18);
            ctx.lineTo(36, 18);
            ctx.lineTo(36, 30);
            ctx.lineTo(10, 30);
            ctx.lineTo(10, 68);
            ctx.lineTo(-10, 68);
            ctx.lineTo(-10, 30);
            ctx.lineTo(-36, 30);
            ctx.lineTo(-36, 18);
            ctx.lineTo(-13, 18);
            ctx.lineTo(-16, -98);
            ctx.closePath();
          };

          drawBlade();
          ctx.fillStyle = bladeGrad;
          ctx.fill();

          // Flowing neon Fresnel rim
          const rimGrad = ctx.createLinearGradient(
            -35,
            -120 + Math.sin(nowSec * 2.2) * 40,
            35,
            70
          );
          rimGrad.addColorStop(0, theme.gradientA);
          rimGrad.addColorStop(0.5, '#EFEFF7');
          rimGrad.addColorStop(1, theme.gradientB);
          ctx.strokeStyle = rimGrad;
          ctx.lineWidth = 2.6;
          ctx.stroke();

          // Internal holographic scanlines clipped to silhouette
          ctx.save();
          ctx.shadowBlur = 0;
          ctx.clip();
          const scanStep = 7;
          const scanOffset = (nowSec * 28) % scanStep;
          ctx.strokeStyle = `rgba(${rB}, ${gB}, ${bB}, 0.32)`;
          ctx.lineWidth = 1;
          for (let y = -130 + scanOffset; y < 80; y += scanStep) {
            ctx.beginPath();
            ctx.moveTo(-45, y);
            ctx.lineTo(45, y);
            ctx.stroke();
          }
          // Specular sweep
          const sweepY = ((nowSec * 70) % 240) - 140;
          const sweep = ctx.createLinearGradient(0, sweepY - 18, 0, sweepY + 18);
          sweep.addColorStop(0, 'rgba(255,255,255,0)');
          sweep.addColorStop(0.5, 'rgba(255,255,255,0.42)');
          sweep.addColorStop(1, 'rgba(255,255,255,0)');
          ctx.fillStyle = sweep;
          ctx.fillRect(-45, sweepY - 18, 90, 36);
          ctx.restore();

          // Stylized forearm block gripping hilt
          ctx.shadowColor = theme.gradientB;
          ctx.shadowBlur = 18;
          ctx.fillStyle = 'rgba(23, 26, 40, 0.85)';
          ctx.strokeStyle = theme.gradientB;
          ctx.lineWidth = 2;
          ctx.beginPath();
          ctx.roundRect(-24, 34, 68, 42, 8);
          ctx.fill();
          ctx.stroke();
          ctx.restore();

          // Left-side shader uniforms inspector tag
          ctx.fillStyle = 'rgba(17, 19, 30, 0.78)';
          ctx.strokeStyle = 'rgba(255, 255, 255, 0.1)';
          ctx.lineWidth = 1;
          ctx.beginPath();
          ctx.roundRect(14, 46, 152, 74, 10);
          ctx.fill();
          ctx.stroke();
          ctx.fillStyle = theme.accentText;
          ctx.font = '600 10px "JetBrains Mono", monospace';
          ctx.textAlign = 'left';
          ctx.fillText('GLSL 150 · UNIFORMS', 24, 64);
          ctx.fillStyle = '#B8B9CC';
          ctx.font = '400 10px "JetBrains Mono", monospace';
          ctx.fillText(`u_Time    ${nowSec.toFixed(2)}s`, 24, 82);
          ctx.fillText(`u_Accent  ${theme.gradientA}`, 24, 97);
          ctx.fillText(`u_Glass   ${toggles.scarGlass ? 'ON' : 'OFF'}`, 24, 112);
        } else {
          ctx.fillStyle = '#8E90A8';
          ctx.font = '500 12px "JetBrains Mono", monospace';
          ctx.textAlign = 'center';
          ctx.fillText('Shader Hands выключен в ClickGUI', width * 0.5, height * 0.5);
        }
      } else if (mode === 'scar-glass') {
        const ix = Math.max(0.18, Math.min(0.82, ptr.x)) * width;
        const iy = Math.max(0.22, Math.min(0.76, ptr.y)) * height;
        const rays = 11;
        const maxRad = Math.hypot(width, height) * 0.62;

        if (toggles.scarGlass) {
          // Chromatic glass refraction wedges
          for (let i = 0; i < rays; i++) {
            const a0 = (i / rays) * Math.PI * 2 + Math.sin(i * 1.9) * 0.12;
            const a1 = ((i + 1) / rays) * Math.PI * 2 + Math.sin((i + 1) * 1.9) * 0.12;
            const drift = Math.sin(nowSec * 1.2 + i) * 3.5;
            const sx = ix + Math.cos((a0 + a1) * 0.5) * drift;
            const sy = iy + Math.sin((a0 + a1) * 0.5) * drift;

            ctx.beginPath();
            ctx.moveTo(sx, sy);
            ctx.lineTo(sx + Math.cos(a0) * maxRad, sy + Math.sin(a0) * maxRad);
            ctx.lineTo(sx + Math.cos(a1) * maxRad, sy + Math.sin(a1) * maxRad);
            ctx.closePath();

            const tint = i % 2 === 0 ? `${rA}, ${gA}, ${bA}` : `${rB}, ${gB}, ${bB}`;
            ctx.fillStyle = `rgba(${tint}, ${0.045 + (i % 3) * 0.025})`;
            ctx.fill();
          }

          // Concentric fracture rings + spiderweb cracks
          const ringRadii = [34, 78, 134];
          for (let rIdx = 0; rIdx < ringRadii.length; rIdx++) {
            const rad = ringRadii[rIdx];
            ctx.beginPath();
            for (let i = 0; i <= rays; i++) {
              const idx = i % rays;
              const ang = (idx / rays) * Math.PI * 2 + Math.sin(idx * 1.9) * 0.12;
              const jitter = rad * (0.86 + ((idx * 7 + rIdx * 3) % 5) * 0.07);
              const px = ix + Math.cos(ang) * jitter;
              const py = iy + Math.sin(ang) * jitter;
              if (i === 0) ctx.moveTo(px, py);
              else ctx.lineTo(px, py);
            }
            ctx.strokeStyle =
              rIdx === 0
                ? `rgba(239, 239, 247, 0.58)`
                : `rgba(${rA}, ${gA}, ${bA}, ${0.42 - rIdx * 0.1})`;
            ctx.lineWidth = rIdx === 0 ? 1.5 : 1.1;
            ctx.stroke();
          }

          // Primary radial cracks with dual-color chromatic edge
          for (let i = 0; i < rays; i++) {
            const ang = (i / rays) * Math.PI * 2 + Math.sin(i * 1.9) * 0.12;
            const ex = ix + Math.cos(ang) * maxRad;
            const ey = iy + Math.sin(ang) * maxRad;

            ctx.strokeStyle = `rgba(${rB}, ${gB}, ${bB}, 0.38)`;
            ctx.lineWidth = 2.4;
            ctx.beginPath();
            ctx.moveTo(ix + 1.5, iy);
            ctx.lineTo(ex + 1.5, ey);
            ctx.stroke();

            ctx.strokeStyle = 'rgba(239, 239, 247, 0.72)';
            ctx.lineWidth = 1.1;
            ctx.beginPath();
            ctx.moveTo(ix, iy);
            ctx.lineTo(ex, ey);
            ctx.stroke();
          }

          // Impact core glow
          const core = ctx.createRadialGradient(ix, iy, 1, ix, iy, 46);
          core.addColorStop(0, 'rgba(255, 255, 255, 0.75)');
          core.addColorStop(0.35, `rgba(${rA}, ${gA}, ${bA}, 0.42)`);
          core.addColorStop(1, 'rgba(0, 0, 0, 0)');
          ctx.fillStyle = core;
          ctx.beginPath();
          ctx.arc(ix, iy, 46, 0, Math.PI * 2);
          ctx.fill();
        } else {
          ctx.fillStyle = '#8E90A8';
          ctx.font = '500 12px "JetBrains Mono", monospace';
          ctx.textAlign = 'center';
          ctx.fillText('Scar Glass выключен в ClickGUI', width * 0.5, height * 0.5);
        }
      } else if (mode === 'trow-pearl') {
        const originX = 48;
        const originY = height - 48;
        const blocksWide = 52;
        const blocksHigh = 24;
        const scaleX = (width - 92) / blocksWide;
        const scaleY = (height - 92) / blocksHigh;

        const targetBlockX = pearlTarget.dist;
        const targetBlockY = pearlTarget.height;
        const sol = solvePearlPitch(targetBlockX, targetBlockY);

        const toCanvas = (bx: number, by: number) => ({
          x: originX + bx * scaleX,
          y: originY - by * scaleY,
        });

        // Axis reference line (ground y = 0)
        ctx.strokeStyle = 'rgba(255, 255, 255, 0.14)';
        ctx.lineWidth = 1;
        ctx.beginPath();
        ctx.moveTo(24, originY);
        ctx.lineTo(width - 24, originY);
        ctx.stroke();

        // Launcher eye point
        ctx.fillStyle = '#EFEFF7';
        ctx.beginPath();
        ctx.arc(originX, originY, 4.5, 0, Math.PI * 2);
        ctx.fill();

        const targetPx = toCanvas(targetBlockX, targetBlockY);

        if (toggles.trowPearl && sol.reachable) {
          // Ballistic arc curve
          const arcGrad = ctx.createLinearGradient(originX, originY, targetPx.x, targetPx.y);
          arcGrad.addColorStop(0, theme.gradientA);
          arcGrad.addColorStop(1, theme.gradientB);
          ctx.strokeStyle = arcGrad;
          ctx.lineWidth = 2.6;
          ctx.beginPath();
          sol.points.forEach((pt, idx) => {
            const c = toCanvas(pt.x, pt.y);
            if (idx === 0) ctx.moveTo(c.x, c.y);
            else ctx.lineTo(c.x, c.y);
          });
          ctx.stroke();

          // Tick markers every 4 ticks
          ctx.fillStyle = `rgba(${rB}, ${gB}, ${bB}, 0.8)`;
          for (let i = 4; i < sol.points.length; i += 4) {
            const c = toCanvas(sol.points[i].x, sol.points[i].y);
            ctx.beginPath();
            ctx.arc(c.x, c.y, 2.2, 0, Math.PI * 2);
            ctx.fill();
          }

          // Animated pearl along solved trajectory
          const phase = (nowSec * 0.55) % 1;
          const idxF = phase * (sol.points.length - 1);
          const i0 = Math.floor(idxF);
          const i1 = Math.min(sol.points.length - 1, i0 + 1);
          const frac = idxF - i0;
          const curBx = sol.points[i0].x + (sol.points[i1].x - sol.points[i0].x) * frac;
          const curBy = sol.points[i0].y + (sol.points[i1].y - sol.points[i0].y) * frac;
          const curPx = toCanvas(curBx, curBy);

          ctx.save();
          ctx.shadowColor = theme.gradientA;
          ctx.shadowBlur = 14;
          ctx.fillStyle = '#EFEFF7';
          ctx.beginPath();
          ctx.arc(curPx.x, curPx.y, 4.5, 0, Math.PI * 2);
          ctx.fill();
          ctx.restore();
        }

        // Authentic pearl-mark.png at target landing
        const markImg = pearlImgRef.current;
        ctx.save();
        ctx.translate(targetPx.x, targetPx.y);
        ctx.rotate(nowSec * 0.8);
        if (markImg) {
          ctx.drawImage(markImg, -18, -18, 36, 36);
        } else {
          ctx.strokeStyle = theme.gradientA;
          ctx.lineWidth = 2;
          ctx.beginPath();
          ctx.arc(0, 0, 13, 0, Math.PI * 2);
          ctx.stroke();
        }
        ctx.restore();

        // Telemetry badge
        ctx.fillStyle = 'rgba(17, 19, 30, 0.84)';
        ctx.strokeStyle = 'rgba(255, 255, 255, 0.1)';
        ctx.lineWidth = 1;
        ctx.beginPath();
        ctx.roundRect(14, 44, 186, 62, 10);
        ctx.fill();
        ctx.stroke();
        ctx.textAlign = 'left';
        ctx.fillStyle = theme.accentText;
        ctx.font = '600 10px "JetBrains Mono", monospace';
        ctx.fillText(
          sol.reachable ? `PITCH ${(-sol.pitchDeg).toFixed(1)}° · ${sol.ticks} TICKS` : 'ВНЕ ДАЛЬНОСТИ',
          24,
          63
        );
        ctx.fillStyle = '#B8B9CC';
        ctx.font = '400 10px "JetBrains Mono", monospace';
        ctx.fillText(`dX=${targetBlockX} бл · dY=${targetBlockY >= 0 ? '+' : ''}${targetBlockY} бл`, 24, 80);
        ctx.fillText('g=0.03 · drag=0.99 · v0=1.5', 24, 95);
      }

      // Optional LyricsText overlay when toggled on in mini ClickGUI
      if (toggles.lyricsText) {
        const vocalEnergy = 0.55 + Math.sin(nowSec * 3.2) * 0.25;
        ctx.save();
        ctx.fillStyle = 'rgba(17, 19, 30, 0.72)';
        ctx.strokeStyle = `rgba(${rA}, ${gA}, ${bA}, ${0.28 + vocalEnergy * 0.25})`;
        ctx.lineWidth = 1;
        const barW = Math.min(256, width - 28);
        const barX = width - barW - 14;
        const barY = height - 38;
        ctx.beginPath();
        ctx.roundRect(barX, barY, barW, 24, 8);
        ctx.fill();
        ctx.stroke();

        // Mini vocal spectrum bars
        for (let b = 0; b < 5; b++) {
          const bh = 4 + Math.abs(Math.sin(nowSec * 4.5 + b * 1.1)) * 10;
          ctx.fillStyle = theme.accentBright;
          ctx.fillRect(barX + 10 + b * 4, barY + 12 - bh / 2, 2.2, bh);
        }
        ctx.fillStyle = '#EFEFF7';
        ctx.font = '500 10px "Montserrat", sans-serif';
        ctx.textAlign = 'left';
        ctx.fillText('LyricsText · FFT 250–4000 Гц', barX + 36, barY + 15.5);
        ctx.restore();
      }

      ctx.restore();
    };

    const tick = (ts: number) => {
      const dt = Math.min(0.05, (ts - lastTs) / 1000);
      lastTs = ts;
      if (!paused) {
        time += dt;
      }
      drawFrame(time);
      if (!paused) {
        rafId = window.requestAnimationFrame(tick);
      }
    };

    drawFrame(time);
    if (!paused) {
      rafId = window.requestAnimationFrame(tick);
    }

    const observer = new ResizeObserver(() => drawFrame(time));
    observer.observe(canvas);

    return () => {
      window.cancelAnimationFrame(rafId);
      observer.disconnect();
    };
  }, [mode, paused, theme, toggles, pearlTarget, assetsReady]);

  const handleCanvasPointer = (ev: React.PointerEvent<HTMLCanvasElement>) => {
    const rect = ev.currentTarget.getBoundingClientRect();
    const nx = Math.max(0, Math.min(1, (ev.clientX - rect.left) / rect.width));
    const ny = Math.max(0, Math.min(1, (ev.clientY - rect.top) / rect.height));
    pointerRef.current = { x: nx, y: ny, active: true };

    if (mode === 'trow-pearl' && (ev.type === 'pointerdown' || ev.buttons === 1)) {
      const dist = Math.round(Math.max(8, Math.min(48, nx * 52)));
      const height = Math.round(Math.max(-2, Math.min(18, (1 - ny) * 24 - 2)));
      setPearlTarget({ dist, height });
    }
  };

  const activeModeSpec = SANDBOX_MODES.find((m) => m.id === mode) ?? SANDBOX_MODES[0];

  return (
    <section
      id="preview"
      aria-labelledby="hero-heading"
      className="relative mx-auto max-w-7xl overflow-x-clip px-4 pt-10 pb-16 sm:px-6 sm:pt-14 sm:pb-20 lg:px-8 lg:pt-16"
    >
      <div className="grid grid-cols-1 items-start gap-10 lg:grid-cols-12 lg:gap-8">
        {/* Left column: Identity, Download CTA, SHA-256, Factual Metrics */}
        <div className="flex min-w-0 flex-col lg:col-span-5">
          <div className="inline-flex w-fit items-center gap-2 rounded-full border border-white/10 bg-[#171A28] px-3 py-1.5 text-xs font-medium text-[#B8B9CC]">
            <span
              aria-hidden="true"
              className="h-2 w-2 rounded-full"
              style={{ backgroundColor: 'var(--accent)' }}
            />
            <span translate="no">Recode by ShadowTLS</span>
            <span className="text-[#8E90A8]" aria-hidden="true">
              /
            </span>
            <span translate="no" className="font-mono text-[11px] text-[#EFEFF7]">
              Fabric 1.21.11
            </span>
          </div>

          <h1
            id="hero-heading"
            translate="no"
            className="mt-5 font-display text-3xl leading-[1.12] font-bold text-[#EFEFF7] sm:text-5xl"
          >
            Kimiko Privacy 1.5
          </h1>

          <p className="mt-4 max-w-xl text-base leading-relaxed text-[#B8B9CC]">
            Автономный клиентский Fabric-мод для Minecraft&nbsp;1.21.11 без телеметрии, подписок и
            привязки к серверам. Пересобранный визуальный стек на Blaze3D, разблокированный гардероб
            и открытый исходный код.
          </p>

          {/* Primary & Secondary Actions */}
          <div className="mt-7 flex flex-wrap items-center gap-3">
            <a
              href={SITE_LINKS.downloadJar}
              className="kimiko-cta inline-flex min-h-12 items-center justify-center gap-2.5 rounded-xl px-5 py-3 text-sm font-semibold"
            >
              <Download className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span>
                Скачать JAR {BUILD_META.releaseVersion} · {BUILD_META.jarSize}
              </span>
            </a>

            <a
              href={SITE_LINKS.repo}
              target="_blank"
              rel="noopener noreferrer"
              className="inline-flex min-h-12 items-center justify-center gap-2 rounded-xl border border-white/12 bg-[#171A28] px-4 py-3 text-sm font-medium text-[#EFEFF7] transition-colors hover:border-white/24 hover:bg-[#1E2234]"
            >
              <Github className="h-4 w-4 shrink-0 text-[#B8B9CC]" aria-hidden="true" />
              <span>Исходный код на GitHub</span>
            </a>
          </div>

          {/* Copyable SHA-256 verification pill */}
          <div className="mt-4 flex flex-col gap-1.5">
            <div className="kimiko-surface flex items-center justify-between gap-2 rounded-xl px-3.5 py-2.5">
              <div className="min-w-0 flex-1">
                <span className="block text-[11px] font-medium text-[#8E90A8]">
                  SHA-256 файла <span translate="no">{BUILD_META.jarName}</span>
                </span>
                <code
                  translate="no"
                  className="mt-0.5 block truncate font-mono text-xs text-[#EFEFF7] tabular-nums"
                >
                  {BUILD_META.sha256}
                </code>
              </div>
              <button
                type="button"
                onClick={copySha}
                aria-label="Скопировать контрольную сумму SHA-256"
                className="flex min-h-9 shrink-0 items-center gap-1.5 rounded-lg border border-white/10 bg-[#11131E] px-2.5 py-1.5 text-xs font-medium text-[#EFEFF7] transition-colors hover:border-white/22 hover:bg-white/6"
              >
                {shaCopied ? (
                  <>
                    <Check
                      className="h-3.5 w-3.5"
                      style={{ color: 'var(--accent-text)' }}
                      aria-hidden="true"
                    />
                    <span>Скопировано</span>
                  </>
                ) : (
                  <>
                    <Copy className="h-3.5 w-3.5 text-[#B8B9CC]" aria-hidden="true" />
                    <span>Копировать</span>
                  </>
                )}
              </button>
            </div>
          </div>

          {/* Factual metric strip */}
          <dl className="mt-7 grid grid-cols-2 gap-3 sm:grid-cols-2">
            {FACTUAL_METRICS.map((item) => (
              <div key={item.label} className="kimiko-surface rounded-xl px-3.5 py-3">
                <dt className="text-xs font-medium text-[#B8B9CC]">{item.label}</dt>
                <dd
                  className="mt-1 font-mono text-xl font-semibold tabular-nums"
                  style={{ color: 'var(--accent-text)' }}
                >
                  {item.value}
                </dd>
                <dd className="mt-0.5 text-[11px] leading-snug text-[#8E90A8]">{item.detail}</dd>
              </div>
            ))}
          </dl>
        </div>

        {/* Right column: Interactive Kimiko ClickGUI & Canvas Visual Sandbox */}
        <div className="min-w-0 lg:col-span-7">
          <div className="kimiko-panel overflow-hidden rounded-2xl">
            {/* Client Window Titlebar */}
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-white/8 bg-[#0E101A]/90 px-4 py-3">
              <div className="flex min-w-0 items-center gap-2.5">
                <img
                  src="./assets/kimiko-logo.svg"
                  alt=""
                  width={16}
                  height={17}
                  className="h-4 w-4 shrink-0 object-contain opacity-90"
                />
                <span translate="no" className="truncate text-xs font-semibold text-[#EFEFF7]">
                  Kimiko ClickGUI · Песочница рендера
                </span>
                <span
                  translate="no"
                  className="hidden rounded-md bg-white/6 px-2 py-0.5 font-mono text-[11px] text-[#B8B9CC] sm:inline"
                >
                  {theme.displayName}
                </span>
              </div>

              <button
                type="button"
                aria-pressed={paused}
                onClick={() => setPaused((p) => !p)}
                className="inline-flex min-h-8 items-center gap-1.5 rounded-lg border border-white/10 bg-[#171A28] px-2.5 py-1 text-xs font-medium text-[#EFEFF7] transition-colors hover:border-white/22 hover:bg-[#1E2234]"
              >
                {paused ? (
                  <>
                    <Play className="h-3.5 w-3.5" aria-hidden="true" />
                    <span>Старт</span>
                  </>
                ) : (
                  <>
                    <Pause className="h-3.5 w-3.5" aria-hidden="true" />
                    <span>Пауза</span>
                  </>
                )}
              </button>
            </div>

            {/* Sandbox Mode Tabs */}
            <div
              role="tablist"
              aria-label="Режимы визуальной песочницы"
              className="grid grid-cols-2 gap-1.5 border-b border-white/8 bg-[#11131E] p-2.5 sm:grid-cols-4"
            >
              {SANDBOX_MODES.map((m, idx) => {
                const Icon = m.icon;
                const active = mode === m.id;
                return (
                  <button
                    key={m.id}
                    ref={(el) => {
                      modeTabRefs.current[idx] = el;
                    }}
                    id={`sandbox-tab-${m.id}`}
                    type="button"
                    role="tab"
                    aria-selected={active}
                    aria-controls="sandbox-tabpanel"
                    tabIndex={active ? 0 : -1}
                    onClick={() => setMode(m.id)}
                    onKeyDown={(e) => {
                      const count = SANDBOX_MODES.length;
                      let nextIdx = -1;
                      if (e.key === 'ArrowRight') nextIdx = (idx + 1) % count;
                      else if (e.key === 'ArrowLeft') nextIdx = (idx - 1 + count) % count;
                      else if (e.key === 'Home') nextIdx = 0;
                      else if (e.key === 'End') nextIdx = count - 1;
                      if (nextIdx >= 0) {
                        e.preventDefault();
                        setMode(SANDBOX_MODES[nextIdx].id);
                        modeTabRefs.current[nextIdx]?.focus();
                      }
                    }}
                    className={`flex min-h-10 items-center justify-center gap-1.5 rounded-xl border px-2.5 py-2 text-xs font-medium transition-colors ${
                      active
                        ? 'kimiko-accent-border kimiko-accent-tint text-[#EFEFF7]'
                        : 'border-transparent bg-[#171A28]/70 text-[#B8B9CC] hover:border-white/10 hover:text-[#EFEFF7]'
                    }`}
                  >
                    <Icon
                      className="h-3.5 w-3.5 shrink-0"
                      style={active ? { color: 'var(--accent-text)' } : undefined}
                      aria-hidden="true"
                    />
                    <span translate="no" className="truncate">
                      {m.shortLabel}
                    </span>
                  </button>
                );
              })}
            </div>

            {/* Main Viewport + Miniature ClickGUI Sidebar */}
            <div
              id="sandbox-tabpanel"
              role="tabpanel"
              aria-labelledby={`sandbox-tab-${mode}`}
              className="grid grid-cols-1 md:grid-cols-12"
            >
              {/* Interactive Canvas */}
              <div className="relative md:col-span-8">
                <canvas
                  ref={canvasRef}
                  role="img"
                  aria-label={`Интерактивная визуализация режима ${activeModeSpec.label}`}
                  onPointerMove={handleCanvasPointer}
                  onPointerDown={handleCanvasPointer}
                  className="block h-[300px] w-full cursor-crosshair sm:h-[332px]"
                />

                {/* Top-left active shader label */}
                <div className="pointer-events-none absolute top-3 left-3 flex items-center gap-2 rounded-lg border border-white/10 bg-[#090A10]/80 px-2.5 py-1 backdrop-blur-md">
                  <span
                    aria-hidden="true"
                    className="h-2 w-2 rounded-full"
                    style={{
                      backgroundColor: paused ? '#8E90A8' : 'var(--accent)',
                    }}
                  />
                  <span translate="no" className="font-mono text-[11px] text-[#EFEFF7]">
                    {activeModeSpec.shaderTag}
                  </span>
                </div>

                {/* Accessible keyboard/button target controls for TrowPearl 1.21.11 */}
                {mode === 'trow-pearl' && (
                  <div className="flex flex-wrap items-center justify-between gap-2 border-t border-white/8 bg-[#0E101A] px-3 py-2 text-xs">
                    <span className="text-[#B8B9CC]">
                      Клик по сцене или настройка цели:
                    </span>
                    <div className="flex items-center gap-2">
                      <label className="flex items-center gap-1.5 text-[#B8B9CC]">
                        <span>Дист.</span>
                        <input
                          type="range"
                          min={10}
                          max={48}
                          value={pearlTarget.dist}
                          onChange={(e) =>
                            setPearlTarget((p) => ({ ...p, dist: Number(e.target.value) }))
                          }
                          aria-label="Дистанция до цели в блоках"
                          className="w-20 accent-[var(--accent)]"
                        />
                        <span className="w-8 font-mono text-[11px] text-[#EFEFF7] tabular-nums">
                          {pearlTarget.dist}м
                        </span>
                      </label>
                      <label className="flex items-center gap-1.5 text-[#B8B9CC]">
                        <span>Выс.</span>
                        <input
                          type="range"
                          min={-2}
                          max={16}
                          value={pearlTarget.height}
                          onChange={(e) =>
                            setPearlTarget((p) => ({ ...p, height: Number(e.target.value) }))
                          }
                          aria-label="Высота цели в блоках"
                          className="w-16 accent-[var(--accent)]"
                        />
                        <span className="w-7 font-mono text-[11px] text-[#EFEFF7] tabular-nums">
                          {pearlTarget.height >= 0 ? `+${pearlTarget.height}` : pearlTarget.height}
                        </span>
                      </label>
                    </div>
                  </div>
                )}
              </div>

              {/* Miniature ClickGUI Module Toggles */}
              <div className="flex flex-col justify-between border-t border-white/8 bg-[#11131E]/95 p-3.5 md:col-span-4 md:border-t-0 md:border-l">
                <div>
                  <div className="flex items-center justify-between pb-2.5">
                    <span className="text-xs font-semibold text-[#EFEFF7]">
                      Модули сцены
                    </span>
                    <span className="font-mono text-[11px] text-[#8E90A8] tabular-nums">
                      {Object.values(toggles).filter(Boolean).length}/{CLICKGUI_TOGGLES.length}
                    </span>
                  </div>

                  <div className="space-y-1.5">
                    {CLICKGUI_TOGGLES.map((item) => {
                      const on = toggles[item.id];
                      return (
                        <button
                          key={item.id}
                          type="button"
                          role="switch"
                          aria-checked={on}
                          onClick={() => handleToggleModule(item)}
                          className={`flex min-h-10 w-full items-center justify-between gap-2 rounded-xl border px-3 py-2 text-left transition-colors ${
                            on
                              ? 'kimiko-accent-border kimiko-accent-tint text-[#EFEFF7]'
                              : 'border-white/6 bg-[#171A28]/70 text-[#B8B9CC] hover:border-white/14 hover:text-[#EFEFF7]'
                          }`}
                        >
                          <span className="min-w-0">
                            <span translate="no" className="block truncate text-xs font-semibold">
                              {item.name}
                            </span>
                            <span translate="no" className="block text-[10px] text-[#8E90A8]">
                              {item.category}
                            </span>
                          </span>
                          <span
                            aria-hidden="true"
                            className="relative inline-flex h-5 w-9 shrink-0 items-center rounded-full border border-white/12 transition-colors"
                            style={{
                              backgroundColor: on ? 'var(--accent-fill)' : '#0D0F18',
                            }}
                          >
                            <span
                              className={`h-3.5 w-3.5 rounded-full bg-[#EFEFF7] transition-transform duration-150 ${
                                on ? 'translate-x-4' : 'translate-x-0.5'
                              }`}
                            />
                          </span>
                        </button>
                      );
                    })}
                  </div>
                </div>

                <p className="mt-3 border-t border-white/8 pt-2.5 text-[11px] leading-relaxed text-[#8E90A8]">
                  Двигайте курсор по сцене для интерактива. Палитра меняется через{' '}
                  <span translate="no" className="text-[#B8B9CC]">
                    ThemeWave
                  </span>{' '}
                  в шапке.
                </p>
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
