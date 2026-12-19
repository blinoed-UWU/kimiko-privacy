import { useRef, useState } from 'react';
import { Check, Copy, Download, ExternalLink, Package, Terminal } from 'lucide-react';
import {
  BUILD_META,
  BUNDLED_JARS,
  DEPENDENCIES,
  INSTALL_PLATFORMS,
  REMAKE_CHANGELOG,
  SITE_LINKS,
} from '../data/siteContent';
import type { InstallPlatform } from '../types';

interface InstallAndChangelogProps {
  onNotify: (text: string) => void;
}

const PLATFORM_ORDER: InstallPlatform[] = ['launcher', 'linux', 'windows', 'macos'];

export function InstallAndChangelog({ onNotify }: InstallAndChangelogProps) {
  const [platform, setPlatform] = useState<InstallPlatform>('launcher');
  const [copiedKey, setCopiedKey] = useState<string | null>(null);
  const tabRefs = useRef<(HTMLButtonElement | null)[]>([]);

  const activeSpec = INSTALL_PLATFORMS[platform];

  const copyText = async (key: string, text: string, label: string) => {
    try {
      await navigator.clipboard.writeText(text);
      setCopiedKey(key);
      onNotify(`${label} скопировано`);
      window.setTimeout(() => setCopiedKey((curr) => (curr === key ? null : curr)), 2000);
    } catch {
      onNotify('Не удалось скопировать автоматически — выделите текст вручную');
    }
  };

  return (
    <>
      {/* Installation Guide */}
      <section
        id="install"
        aria-labelledby="install-heading"
        className="mx-auto max-w-7xl overflow-x-clip border-t border-white/8 px-4 py-16 sm:px-6 sm:py-20 lg:px-8"
      >
        <div className="flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
          <div>
            <h2 id="install-heading" className="font-display text-2xl font-bold text-[#EFEFF7] sm:text-3xl">
              Установка и требования
            </h2>
            <p className="mt-2 max-w-2xl text-sm leading-relaxed text-[#B8B9CC]">
              Зависимости сверены с <code translate="no" className="font-mono text-xs text-[#EFEFF7]">fabric.mod.json</code>.
              Встроенные библиотеки (GeckoLib, Opus, RNNoise, JNA) уже упакованы внутри JAR.
            </p>
          </div>

          <a
            href={SITE_LINKS.downloadJar}
            className="kimiko-cta inline-flex min-h-10 w-fit items-center gap-2 rounded-xl px-4 py-2 text-xs font-semibold"
          >
            <Download className="h-3.5 w-3.5" aria-hidden="true" />
            <span>
              Скачать {BUILD_META.jarName} ({BUILD_META.jarSize})
            </span>
          </a>
        </div>

        <div className="mt-8 grid grid-cols-1 gap-6 lg:grid-cols-12">
          {/* Left: Tabbed Install Guide */}
          <div className="kimiko-panel flex min-w-0 flex-col rounded-2xl p-4 sm:p-6 lg:col-span-7">
            <div
              role="tablist"
              aria-label="Выбор лаунчера или операционной системы"
              className="flex flex-wrap gap-1.5 border-b border-white/8 pb-4"
            >
              {PLATFORM_ORDER.map((id, idx) => {
                const active = platform === id;
                return (
                  <button
                    key={id}
                    ref={(el) => {
                      tabRefs.current[idx] = el;
                    }}
                    id={`install-tab-${id}`}
                    type="button"
                    role="tab"
                    aria-selected={active}
                    aria-controls="install-tabpanel"
                    tabIndex={active ? 0 : -1}
                    onClick={() => setPlatform(id)}
                    onKeyDown={(e) => {
                      const count = PLATFORM_ORDER.length;
                      let nextIdx = -1;
                      if (e.key === 'ArrowRight') nextIdx = (idx + 1) % count;
                      else if (e.key === 'ArrowLeft') nextIdx = (idx - 1 + count) % count;
                      else if (e.key === 'Home') nextIdx = 0;
                      else if (e.key === 'End') nextIdx = count - 1;
                      if (nextIdx >= 0) {
                        e.preventDefault();
                        setPlatform(PLATFORM_ORDER[nextIdx]);
                        tabRefs.current[nextIdx]?.focus();
                      }
                    }}
                    className={`min-h-10 rounded-xl border px-3.5 py-2 text-xs font-semibold transition-colors ${
                      active
                        ? 'kimiko-accent-border kimiko-accent-tint text-[#EFEFF7]'
                        : 'border-white/6 bg-[#171A28] text-[#B8B9CC] hover:border-white/16 hover:text-[#EFEFF7]'
                    }`}
                  >
                    <span translate="no">{INSTALL_PLATFORMS[id].label}</span>
                  </button>
                );
              })}
            </div>

            <div
              id="install-tabpanel"
              role="tabpanel"
              aria-labelledby={`install-tab-${platform}`}
              className="mt-5 min-w-0 flex-1"
            >
              <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-white/8 bg-[#0E101A] px-3.5 py-2.5 text-xs">
                <span className="text-[#8E90A8]">Каталог модов:</span>
                <code translate="no" className="font-mono text-[#EFEFF7] break-all">
                  {activeSpec.pathHint}
                </code>
              </div>

              <ol className="mt-5 space-y-3">
                {activeSpec.steps.map((step, i) => (
                  <li key={step} className="flex items-start gap-3 text-sm leading-relaxed text-[#B8B9CC]">
                    <span
                      className="mt-0.5 flex h-6 w-6 shrink-0 items-center justify-center rounded-lg font-mono text-xs font-semibold tabular-nums"
                      style={{
                        backgroundColor: 'color-mix(in srgb, var(--accent) 18%, #11131E)',
                        color: 'var(--accent-text)',
                      }}
                    >
                      {i + 1}
                    </span>
                    <span>{step}</span>
                  </li>
                ))}
              </ol>

              {/* Copyable Terminal / Verification Command */}
              <div className="mt-6 max-w-full overflow-hidden rounded-xl border border-white/10 bg-[#0B0C14]">
                <div className="flex flex-wrap items-center justify-between gap-2 border-b border-white/8 px-3.5 py-2">
                  <span className="flex min-w-0 items-center gap-1.5 text-xs font-medium text-[#B8B9CC]">
                    <Terminal className="h-3.5 w-3.5 shrink-0 text-[#8E90A8]" aria-hidden="true" />
                    <span className="truncate">{activeSpec.commandLabel}</span>
                  </span>
                  <button
                    type="button"
                    onClick={() => copyText(`cmd-${platform}`, activeSpec.command, 'Команда')}
                    className="inline-flex min-h-8 items-center gap-1.5 rounded-lg border border-white/10 bg-[#171A28] px-2.5 py-1 text-xs font-medium text-[#EFEFF7] transition-colors hover:border-white/22"
                  >
                    {copiedKey === `cmd-${platform}` ? (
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
                <pre
                  translate="no"
                  className="max-w-full overflow-x-auto p-3.5 font-mono text-xs leading-relaxed text-[#EFEFF7]"
                >
                  <code>{activeSpec.command}</code>
                </pre>
              </div>
            </div>
          </div>

          {/* Right: Semantic fabric.mod.json Dependencies Table + Bundled JARs */}
          <div className="flex min-w-0 flex-col gap-5 lg:col-span-5">
            <div className="kimiko-panel min-w-0 overflow-hidden rounded-2xl">
              <div className="flex items-center justify-between border-b border-white/8 px-5 py-3.5">
                <h3 className="font-display text-sm font-semibold text-[#EFEFF7]">
                  Зависимости <span translate="no">fabric.mod.json</span>
                </h3>
                <span translate="no" className="font-mono text-[11px] text-[#8E90A8]">
                  schemaVersion 1
                </span>
              </div>

              <div className="overflow-x-auto">
                <table className="w-full border-collapse text-left text-xs">
                  <thead>
                    <tr className="border-b border-white/8 bg-[#0E101A] text-[#8E90A8]">
                      <th scope="col" className="px-4 py-2.5 font-medium">
                        Компонент
                      </th>
                      <th scope="col" className="px-4 py-2.5 font-medium">
                        Версия
                      </th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-white/6">
                    {DEPENDENCIES.map((dep) => (
                      <tr key={dep.name} className="bg-[#11131E]/60">
                        <td className="px-4 py-3">
                          <div translate="no" className="font-semibold text-[#EFEFF7]">
                            {dep.name}
                          </div>
                          <div className="mt-0.5 text-[11px] text-[#8E90A8]">{dep.note}</div>
                        </td>
                        <td className="px-4 py-3 align-top">
                          <span
                            translate="no"
                            className="inline-block whitespace-nowrap rounded-md border border-white/10 bg-[#171A28] px-2 py-0.5 font-mono text-[11px] font-medium text-[#EFEFF7] tabular-nums"
                          >
                            {dep.requirement}
                          </span>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>

            {/* Bundled META-INF/jars */}
            <div className="kimiko-surface rounded-2xl p-5">
              <div className="flex items-center gap-2 text-xs font-semibold text-[#EFEFF7]">
                <Package
                  className="h-4 w-4 shrink-0"
                  style={{ color: 'var(--accent-text)' }}
                  aria-hidden="true"
                />
                <span>Уже встроено в JAR (отдельно качать не нужно)</span>
              </div>
              <ul className="mt-3 flex flex-wrap gap-1.5">
                {BUNDLED_JARS.map((jar) => (
                  <li
                    key={jar}
                    translate="no"
                    className="rounded-lg border border-white/8 bg-[#11131E] px-2.5 py-1 font-mono text-[11px] text-[#B8B9CC]"
                  >
                    {jar}
                  </li>
                ))}
              </ul>
            </div>
          </div>
        </div>
      </section>

      {/* Remake Changelog Timeline */}
      <section
        id="changelog"
        aria-labelledby="changelog-heading"
        className="mx-auto max-w-7xl border-t border-white/8 px-4 py-16 sm:px-6 sm:py-20 lg:px-8"
      >
        <div className="flex flex-col gap-4 md:flex-row md:items-end md:justify-between">
          <div>
            <h2 id="changelog-heading" className="font-display text-2xl font-bold text-[#EFEFF7] sm:text-3xl">
              История изменений ремейка
            </h2>
            <p className="mt-2 max-w-2xl text-sm leading-relaxed text-[#B8B9CC]">
              Хронология этапов разработки из встроенного экрана новостей{' '}
              <code translate="no" className="font-mono text-xs text-[#EFEFF7]">NewsPage.java</code> и
              релиза <code translate="no" className="font-mono text-xs text-[#EFEFF7]">{SITE_LINKS.releaseTag}</code>.
            </p>
          </div>

          <a
            href={SITE_LINKS.releasePage}
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex min-h-10 w-fit items-center gap-2 rounded-xl border border-white/12 bg-[#171A28] px-4 py-2 text-xs font-semibold text-[#EFEFF7] transition-colors hover:border-white/24 hover:bg-[#1E2234]"
          >
            <span>Страница релиза на GitHub</span>
            <ExternalLink className="h-3.5 w-3.5 text-[#B8B9CC]" aria-hidden="true" />
          </a>
        </div>

        <ol className="relative mt-8 space-y-4 before:absolute before:top-4 before:bottom-4 before:left-3.5 before:w-px before:bg-white/10 sm:before:left-5">
          {REMAKE_CHANGELOG.map((entry, idx) => (
            <li key={`${entry.version}-${entry.date}`} className="relative pl-10 sm:pl-14">
              <span
                aria-hidden="true"
                className="absolute top-6 left-2 h-3.5 w-3.5 rounded-full border-2 border-[#090A10] sm:left-3.5"
                style={{
                  backgroundColor: idx === 0 ? 'var(--accent)' : '#393E59',
                }}
              />

              <article
                className={`kimiko-panel rounded-2xl p-5 ${idx === 0 ? 'kimiko-accent-border' : ''}`}
              >
                <div className="flex flex-wrap items-center gap-2.5">
                  <span
                    className="rounded-lg px-2.5 py-0.5 font-mono text-xs font-semibold"
                    style={
                      idx === 0
                        ? {
                            backgroundColor: 'color-mix(in srgb, var(--accent) 20%, #11131E)',
                            color: 'var(--accent-text)',
                          }
                        : {
                            backgroundColor: '#171A28',
                            color: '#EFEFF7',
                          }
                    }
                  >
                    {entry.version}
                  </span>
                  <time className="font-mono text-xs text-[#8E90A8] tabular-nums">
                    {entry.date}
                  </time>
                </div>

                <h3 className="mt-3 font-display text-base font-semibold text-[#EFEFF7] sm:text-lg">
                  {entry.title}
                </h3>
                <p className="mt-1.5 text-sm leading-relaxed text-[#B8B9CC]">{entry.summary}</p>

                <ul className="mt-3.5 space-y-1.5 border-t border-white/6 pt-3">
                  {entry.highlights.map((hl) => (
                    <li key={hl} className="flex items-start gap-2 text-xs text-[#B8B9CC]">
                      <Check
                        className="mt-0.5 h-3.5 w-3.5 shrink-0"
                        style={{ color: 'var(--accent-text)' }}
                        aria-hidden="true"
                      />
                      <span>{hl}</span>
                    </li>
                  ))}
                </ul>
              </article>
            </li>
          ))}
        </ol>
      </section>
    </>
  );
}
