import { useEffect, useState, useSyncExternalStore } from 'react';

import { applyDocumentLang, resolveInitialLocale } from '../locale';
import { useI18n } from './context';

export function useLocale(): string {
  const i18n = useI18n();
  return useSyncExternalStore(
    (listener) => i18n.onLocaleChange(listener),
    () => i18n.locale,
    () => i18n.locale
  );
}

export function useInitialLocale(): boolean {
  const i18n = useI18n();
  const [ready, setReady] = useState(false);

  useEffect(() => {
    const target = resolveInitialLocale(i18n.availableLocales, i18n.locale);
    if (target === i18n.locale) {
      setReady(true);
      return;
    }
    applyDocumentLang(target);
    let active = true;
    void i18n.setLocale(target).finally(() => {
      if (active) {
        setReady(true);
      }
    });
    return () => {
      active = false;
    };
  }, [i18n]);

  return ready;
}

export function useDocumentTitle(): void {
  const i18n = useI18n();
  const locale = useLocale();

  useEffect(() => {
    document.title = i18n.t('app.title');
  }, [i18n, locale]);
}