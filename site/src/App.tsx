import { useCallback, useRef, useState } from 'react';
import { ThemeProvider } from './context/ThemeContext';
import { Header } from './components/Header';
import { HeroSandbox } from './components/HeroSandbox';
import { ModulesExplorer } from './components/ModulesExplorer';
import { WardrobeShowcase } from './components/WardrobeShowcase';
import { DurakTable } from './components/DurakTable';
import { PrivacySection } from './components/PrivacySection';
import { InstallAndChangelog } from './components/InstallAndChangelog';
import { Footer } from './components/Footer';
import { ToastRegion, type ToastMessage } from './components/Toast';

export function App() {
  const [toast, setToast] = useState<ToastMessage | null>(null);
  const timerRef = useRef<number | null>(null);

  const notify = useCallback((text: string, tone: 'success' | 'info' = 'success') => {
    if (timerRef.current !== null) {
      window.clearTimeout(timerRef.current);
    }
    setToast({ id: Date.now(), text, tone });
    timerRef.current = window.setTimeout(() => {
      setToast(null);
      timerRef.current = null;
    }, 2800);
  }, []);

  return (
    <ThemeProvider>
      <div className="relative min-h-screen overflow-x-clip bg-[#090A10] text-[#EFEFF7]">
        {/* Ambient ThemeWave Atmosphere + Calibration Grid */}
        <div
          aria-hidden="true"
          className="kimiko-atmosphere pointer-events-none fixed inset-0 z-0"
        />
        <div
          aria-hidden="true"
          className="kimiko-grid-bg pointer-events-none fixed inset-0 z-0"
        />

        <div className="relative z-10 flex min-h-screen flex-col">
          <Header onNotify={notify} />

          <main id="main-content" className="flex-1">
            <HeroSandbox onNotify={notify} />
            <ModulesExplorer />
            <WardrobeShowcase onNotify={notify} />
            <DurakTable />
            <PrivacySection />
            <InstallAndChangelog onNotify={notify} />
          </main>

          <Footer />
        </div>

        <ToastRegion toast={toast} />
      </div>
    </ThemeProvider>
  );
}

export default App;
