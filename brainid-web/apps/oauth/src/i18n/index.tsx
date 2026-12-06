import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';

import {
  applyDocumentLang,
  createI18n,
  persistLocale,
  readStoredLocale,
  type MessageParams,
  type MessageTree
} from '@brainid/i18n';

import en from './locales/en.json';
import zhCn from './locales/zh_cn.json';

const messages: Record<string, MessageTree> = { 'zh-CN': zhCn, en };
const storedLocale = readStoredLocale();

const initialLocale =
  storedLocale && storedLocale in messages
    ? storedLocale
    : typeof navigator !== 'undefined' && navigator.language.toLowerCase().startsWith('en')
      ? 'en'
      : 'zh-CN';

export const i18n = createI18n({
  defaultLocale: initialLocale,
  fallbackLocale: 'en',
  messages
});

type I18nContextValue = {
  locale: string;
  t: (key: string, params?: MessageParams) => string;
  setLocale: (locale: string) => void;
};

const I18nContext = createContext<I18nContextValue | null>(null);

export function I18nProvider({ children }: { children: ReactNode }) {
  const [locale, setLocaleState] = useState(i18n.locale);

  useEffect(() => {
    applyDocumentLang(i18n.locale);
    return i18n.onLocaleChange((next) => {
      setLocaleState(next);
      applyDocumentLang(next);
      persistLocale(next);
    });
  }, []);

  const value = useMemo<I18nContextValue>(
    () => ({
      locale,
      t: (key, params) => i18n.t(key, params),
      setLocale: (next) => {
        void i18n.setLocale(next);
      }
    }),
    [locale]
  );

  return <I18nContext.Provider value={value}>{children}</I18nContext.Provider>;
}

export function useI18n() {
  const context = useContext(I18nContext);
  if (!context) {
    throw new Error('useI18n must be used inside I18nProvider');
  }
  return context;
}
