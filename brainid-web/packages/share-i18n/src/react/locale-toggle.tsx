import { applyDocumentLang, persistLocale } from '../locale';
import { useI18n } from './context';
import { useLocale } from './hooks';

const NEXT_LOCALE: Record<string, { locale: string; label: string }> = {
  'en-US': { locale: 'zh-CN', label: '中文' },
  'zh-CN': { locale: 'en-US', label: 'EN' }
};

export function LocaleToggle() {
  const i18n = useI18n();
  const locale = useLocale();
  const next = NEXT_LOCALE[locale] ?? NEXT_LOCALE['en-US'];

  function toggle() {
    persistLocale(next.locale);
    applyDocumentLang(next.locale);
    void i18n.setLocale(next.locale);
  }

  return (
    <button
      aria-label={i18n.t('language.switch')}
      className="fixed right-5 bottom-5 z-20 inline-flex items-center gap-1.5 rounded-full border border-border bg-card px-3 py-1.5 text-xs font-medium text-muted-foreground shadow-sm transition-colors outline-none hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50"
      type="button"
      onClick={toggle}
    >
      <GlobeIcon className="size-3.5" />
      {next.label}
    </button>
  );
}

function GlobeIcon({ className }: Readonly<{ className?: string }>) {
  return (
    <svg
      aria-hidden="true"
      className={className}
      fill="none"
      stroke="currentColor"
      strokeLinecap="round"
      strokeLinejoin="round"
      strokeWidth="1.6"
      viewBox="0 0 24 24"
    >
      <circle cx="12" cy="12" r="9" />
      <path d="M3.5 12h17" />
      <path d="M12 3a14.5 14.5 0 0 1 0 18" />
      <path d="M12 3a14.5 14.5 0 0 0 0 18" />
    </svg>
  );
}