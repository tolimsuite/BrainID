import { useCallback, useEffect, useSyncExternalStore } from 'react';

import { applyDocumentLang, persistLocale, resolveInitialLocale } from '../locale';
import type { Locale, MessageParams } from '../types';
import { useI18n } from './context';

export function useLocale(): Locale {
  const i18n = useI18n();
  return useSyncExternalStore(
    (listener) => i18n.onLocaleChange(listener),
    () => i18n.locale,
    () => i18n.locale
  );
}

// Runs after hydration so the server-resolved locale stays stable during SSR and hydration.
export function useClientLocaleSync(): void {
  const i18n = useI18n();

  useEffect(() => {
    const target = resolveInitialLocale(i18n.availableLocales, i18n.locale);
    applyDocumentLang(target);
    persistLocale(target);
    if (target === i18n.locale) {
      return;
    }
    void i18n.setLocale(target);
  }, [i18n]);
}

export function useLocaleSwitcher(): (locale: Locale) => Promise<void> {
  const i18n = useI18n();

  return useCallback(
    async (locale: Locale) => {
      persistLocale(locale);
      applyDocumentLang(locale);
      await i18n.setLocale(locale);
    },
    [i18n]
  );
}

export function useTranslation(): (key: string, params?: MessageParams) => string {
  const i18n = useI18n();
  useLocale();
  return useCallback((key: string, params?: MessageParams) => i18n.t(key, params), [i18n]);
}

export function useDocumentTitle(): void {
  const i18n = useI18n();
  const locale = useLocale();

  useEffect(() => {
    document.title = i18n.t('app.title');
  }, [i18n, locale]);
}
