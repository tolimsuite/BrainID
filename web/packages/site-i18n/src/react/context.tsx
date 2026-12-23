import { createContext, useContext } from 'react';
import type { ReactNode } from 'react';

import type { I18n } from '../i18n';

const I18nContext = createContext<I18n | null>(null);

export function I18nProvider({ children, i18n }: Readonly<{ children: ReactNode; i18n: I18n }>) {
  return <I18nContext.Provider value={i18n}>{children}</I18nContext.Provider>;
}

export function useI18n(): I18n {
  const i18n = useContext(I18nContext);
  if (i18n === null) {
    throw new Error('useI18n requires an I18nProvider');
  }
  return i18n;
}
