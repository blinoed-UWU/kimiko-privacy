import { ExternalLink, Github, Shield } from 'lucide-react';
import { BUILD_META, SITE_LINKS } from '../data/siteContent';

export function Footer() {
  const links = [
    { label: 'Репозиторий GitHub', href: SITE_LINKS.repo },
    { label: `Релиз ${SITE_LINKS.releaseTag}`, href: SITE_LINKS.releasePage },
    { label: 'Сообщить об ошибке (Issues)', href: SITE_LINKS.issues },
    { label: 'Сборки CI Actions', href: SITE_LINKS.actions },
    { label: 'Политика безопасности', href: SITE_LINKS.security },
  ];

  return (
    <footer className="border-t border-white/8 bg-[#0B0C14]">
      <div className="mx-auto max-w-7xl px-4 py-12 sm:px-6 lg:px-8">
        <div className="grid grid-cols-1 gap-8 md:grid-cols-12 md:items-start">
          <div className="md:col-span-6">
            <div className="flex items-center gap-2.5">
              <img
                src="./assets/kimiko-logo.svg"
                alt=""
                width={24}
                height={25}
                decoding="async"
                className="h-6 w-6 object-contain"
              />
              <span translate="no" className="font-display text-base font-bold text-[#EFEFF7]">
                Kimiko Privacy {BUILD_META.version}
              </span>
            </div>
            <p className="mt-3 max-w-md text-xs leading-relaxed text-[#B8B9CC]">
              <span translate="no">Recode by ShadowTLS</span> — автономный Fabric-мод для
              Minecraft&nbsp;{BUILD_META.mcVersion}. Открытый исходный код, воспроизводимая сборка,
              0&nbsp;телеметрии и локальная разблокировка всех визуальных подсистем.
            </p>
            <div className="mt-4 inline-flex items-center gap-2 rounded-lg border border-white/8 bg-[#11131E] px-3 py-1.5 font-mono text-[11px] text-[#8E90A8]">
              <Shield
                className="h-3.5 w-3.5 shrink-0"
                style={{ color: 'var(--accent-text)' }}
                aria-hidden="true"
              />
              <span>
                Не является официальным продуктом Mojang AB и не связано с Microsoft.
              </span>
            </div>
          </div>

          <div className="md:col-span-6 md:flex md:flex-col md:items-end">
            <h2 className="font-display text-xs font-semibold text-[#EFEFF7]">
              Ссылки проекта
            </h2>
            <ul className="mt-3 grid grid-cols-1 gap-2 sm:grid-cols-2 md:text-right">
              {links.map((link) => (
                <li key={link.href}>
                  <a
                    href={link.href}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="inline-flex items-center gap-1.5 text-xs font-medium text-[#B8B9CC] transition-colors hover:text-[#EFEFF7]"
                  >
                    <span>{link.label}</span>
                    <ExternalLink className="h-3 w-3 shrink-0 text-[#8E90A8]" aria-hidden="true" />
                  </a>
                </li>
              ))}
            </ul>

            <a
              href={SITE_LINKS.repo}
              target="_blank"
              rel="noopener noreferrer"
              className="mt-5 inline-flex min-h-9 items-center gap-2 rounded-xl border border-white/10 bg-[#171A28] px-3.5 py-2 text-xs font-medium text-[#EFEFF7] transition-colors hover:border-white/20"
            >
              <Github className="h-4 w-4 text-[#B8B9CC]" aria-hidden="true" />
              <span translate="no">blinoed-UWU/kimiko-privacy</span>
            </a>
          </div>
        </div>
      </div>
    </footer>
  );
}
