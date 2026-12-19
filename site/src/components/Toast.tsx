import { Check, Info } from 'lucide-react';

export interface ToastMessage {
  id: number;
  text: string;
  tone?: 'success' | 'info';
}

export function ToastRegion({ toast }: { toast: ToastMessage | null }) {
  return (
    <div
      role="status"
      aria-live="polite"
      aria-atomic="true"
      className="pointer-events-none fixed right-4 bottom-4 z-50 flex max-w-sm justify-end sm:right-6 sm:bottom-6"
    >
      {toast && (
        <div
          key={toast.id}
          className="kimiko-panel kimiko-accent-border pointer-events-auto flex items-center gap-2.5 rounded-xl px-4 py-3 text-sm font-medium text-[#EFEFF7] shadow-2xl"
        >
          <span
            className="flex h-6 w-6 shrink-0 items-center justify-center rounded-lg"
            style={{
              backgroundColor: 'color-mix(in srgb, var(--accent) 20%, transparent)',
              color: 'var(--accent-text)',
            }}
          >
            {toast.tone === 'info' ? (
              <Info className="h-3.5 w-3.5" aria-hidden="true" />
            ) : (
              <Check className="h-3.5 w-3.5" aria-hidden="true" />
            )}
          </span>
          <span className="leading-snug">{toast.text}</span>
        </div>
      )}
    </div>
  );
}
