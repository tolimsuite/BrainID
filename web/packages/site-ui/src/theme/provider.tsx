import { ConfigProvider } from 'antd';
import type { ConfigProviderProps } from 'antd';
import { useEffect, useLayoutEffect, useMemo, useState } from 'react';
import type { ReactElement, ReactNode } from 'react';

import {
  SITE_ACCENT_CSS_VARIABLES,
  getSiteAccentCssVariables,
  getSiteThemeConfig,
  resolveThemeMode,
  useThemeStore
} from './theme';
import type { ResolvedTheme } from './theme';
import './tokens.css';

function readPrefersDark(): boolean {
  if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
    return false;
  }
  return window.matchMedia('(prefers-color-scheme: dark)').matches;
}

function usePrefersDark(): boolean {
  const [prefersDark, setPrefersDark] = useState(readPrefersDark);

  useEffect(() => {
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
      return undefined;
    }
    const media = window.matchMedia('(prefers-color-scheme: dark)');
    const handleChange = (event: MediaQueryListEvent): void => {
      setPrefersDark(event.matches);
    };
    setPrefersDark(media.matches);
    media.addEventListener('change', handleChange);
    return () => {
      media.removeEventListener('change', handleChange);
    };
  }, []);

  return prefersDark;
}

export function useResolvedTheme(): ResolvedTheme {
  const mode = useThemeStore((state) => state.mode);
  return resolveThemeMode(mode, usePrefersDark());
}

export interface SiteThemeProviderProps {
  children: ReactNode;
  locale?: ConfigProviderProps['locale'];
}

export function SiteThemeProvider({ children, locale }: SiteThemeProviderProps): ReactElement {
  const resolved = useResolvedTheme();
  const primaryColor = useThemeStore((state) => state.primaryColor);
  const themeConfig = useMemo(
    () => getSiteThemeConfig(resolved, primaryColor),
    [primaryColor, resolved]
  );

  useLayoutEffect(() => {
    const root = document.documentElement;
    root.dataset.theme = resolved;
    root.style.colorScheme = resolved;
    const accentVariables = getSiteAccentCssVariables(resolved, primaryColor);
    for (const name of SITE_ACCENT_CSS_VARIABLES) {
      const value = accentVariables?.[name];
      if (value) {
        root.style.setProperty(name, value);
      } else {
        root.style.removeProperty(name);
      }
    }
    ConfigProvider.config({
      holderRender: (children) => (
        <ConfigProvider locale={locale} theme={themeConfig}>
          {children}
        </ConfigProvider>
      )
    });
    return () => {
      ConfigProvider.config({ holderRender: undefined });
    };
  }, [locale, primaryColor, resolved, themeConfig]);

  return (
    <ConfigProvider locale={locale} theme={themeConfig}>
      {children}
    </ConfigProvider>
  );
}
