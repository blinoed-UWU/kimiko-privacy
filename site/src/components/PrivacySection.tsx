import { AudioWaveform, Check, KeyRound, Lock, ShieldAlert } from 'lucide-react';
import { PRIVACY_AUDIT_ITEMS } from '../data/siteContent';

const ITEM_ICONS = [ShieldAlert, KeyRound, Lock, AudioWaveform] as const;

export function PrivacySection() {
  return (
    <section
      id="privacy"
      aria-labelledby="privacy-heading"
      className="mx-auto max-w-7xl border-t border-white/8 px-4 py-16 sm:px-6 sm:py-20 lg:px-8"
    >
      <div className="max-w-3xl">
        <h2 id="privacy-heading" className="font-display text-2xl font-bold text-[#EFEFF7] sm:text-3xl">
          Приватность и архитектура, проверяемые в исходном коде
        </h2>
        <p className="mt-2.5 text-sm leading-relaxed text-[#B8B9CC]">
          Каждое утверждение о приватности привязано к конкретному классу в{' '}
          <code translate="no" className="font-mono text-xs text-[#EFEFF7]">KimikoSRC</code> и
          проверяется сборкой из исходников или инспекцией байткода через{' '}
          <code translate="no" className="font-mono text-xs text-[#EFEFF7]">javap</code>.
        </p>
      </div>

      {/* Audit Ledger Grid */}
      <div className="mt-8 grid grid-cols-1 gap-4 lg:grid-cols-2">
        {PRIVACY_AUDIT_ITEMS.map((item, idx) => {
          const Icon = ITEM_ICONS[idx % ITEM_ICONS.length];
          return (
            <article
              key={item.id}
              className="kimiko-panel flex min-w-0 flex-col justify-between rounded-2xl p-4 sm:p-6"
            >
              <div className="min-w-0">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span
                    className="inline-flex max-w-full items-center gap-2 rounded-lg border px-2.5 py-1 font-mono text-xs font-medium"
                    style={{
                      borderColor: 'color-mix(in srgb, var(--accent) 36%, rgba(255,255,255,0.08))',
                      backgroundColor: 'color-mix(in srgb, var(--accent) 12%, #11131E)',
                      color: 'var(--accent-text)',
                    }}
                  >
                    <Icon className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
                    <span translate="no" className="truncate">{item.badge}</span>
                  </span>
                </div>

                <h3 className="mt-4 font-display text-lg font-semibold text-[#EFEFF7]">
                  {item.title}
                </h3>
                <p className="mt-2 text-sm leading-relaxed text-[#B8B9CC]">{item.summary}</p>

                <ul className="mt-4 space-y-2 border-t border-white/8 pt-4">
                  {item.details.map((line) => (
                    <li key={line} className="flex items-start gap-2 text-xs leading-relaxed text-[#B8B9CC]">
                      <Check
                        className="mt-0.5 h-3.5 w-3.5 shrink-0"
                        style={{ color: 'var(--accent-text)' }}
                        aria-hidden="true"
                      />
                      <span>{line}</span>
                    </li>
                  ))}
                </ul>
              </div>

              <div className="mt-5 min-w-0 rounded-xl border border-white/8 bg-[#0D0F18] px-3.5 py-2.5">
                <span className="block text-[11px] font-medium text-[#8E90A8]">
                  {item.proofLabel}
                </span>
                <code translate="no" className="mt-0.5 block font-mono text-xs text-[#EFEFF7] break-words">
                  {item.proofValue}
                </code>
              </div>
            </article>
          );
        })}
      </div>

      {/* Concise Factual Footprint Strip */}
      <div className="kimiko-surface mt-5 grid grid-cols-1 gap-3 rounded-2xl p-4 sm:grid-cols-3">
        <div className="rounded-xl bg-[#11131E] px-4 py-3">
          <div className="font-mono text-sm font-semibold text-[#EFEFF7]">
            6 языков · 1927 ключей
          </div>
          <p className="mt-1 text-xs text-[#8E90A8]">
            Полная локализация интерфейса и настроек через встроенную систему{' '}
            <code translate="no" className="font-mono text-[#B8B9CC]">I18n</code>.
          </p>
        </div>
        <div className="rounded-xl bg-[#11131E] px-4 py-3">
          <div className="font-mono text-sm font-semibold text-[#EFEFF7]">
            14 косметик + 9 скинов робота
          </div>
          <p className="mt-1 text-xs text-[#8E90A8]">
            Все модели и текстуры вшиты локально — без проверок подписки и платных серверов.
          </p>
        </div>
        <div className="rounded-xl bg-[#11131E] px-4 py-3">
          <div className="font-mono text-sm font-semibold text-[#EFEFF7]">
            0 телеметрии · 0 вебхуков
          </div>
          <p className="mt-1 text-xs text-[#8E90A8]">
            Любой желающий может собрать JAR из репозитория командой{' '}
            <code translate="no" className="font-mono text-[#B8B9CC]">./gradlew build</code>.
          </p>
        </div>
      </div>
    </section>
  );
}
