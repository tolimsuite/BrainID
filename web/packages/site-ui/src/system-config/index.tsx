import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { ReactElement, ReactNode } from 'react';

import { normalizeHexColor, normalizeThemeMode, useThemeStore } from '../theme/theme';
import type { ThemeMode } from '../theme/theme';

export type LoginBackgroundPreset = 'default' | 'warm' | 'ocean' | 'forest' | 'night';

export const LOGIN_BACKGROUND_PRESETS: readonly LoginBackgroundPreset[] = [
  'default',
  'warm',
  'ocean',
  'forest',
  'night'
];

export const THEME_COLOR_PRESETS = [
  '#ff7f16',
  '#1677ff',
  '#2f9e77',
  '#8c6ab2',
  '#e5484d'
] as const;

export type ThemeColorPreset = (typeof THEME_COLOR_PRESETS)[number];

export interface SystemBranding {
  name: string;
  iconUrl: string;
  loginSubtitle: string;
  loginBackground: LoginBackgroundPreset;
  primaryColor: string;
  footerText: string;
  copyright: string;
  themeMode: ThemeMode;
  showFooter: boolean;
}

export type SystemBrandingLoader = () => Promise<Partial<SystemBranding> | SystemBranding>;

export interface SystemConfigContextValue extends SystemBranding {
  loading: boolean;
  reload: () => Promise<SystemBranding>;
}

export const DEFAULT_SYSTEM_BRANDING: SystemBranding = {
  name: 'BrainID',
  iconUrl: '/ui-assets/BrainID.svg',
  loginSubtitle: '',
  loginBackground: 'default',
  primaryColor: '',
  footerText: '',
  copyright: '',
  themeMode: 'system',
  showFooter: true
};

const SYSTEM_UI_TITLE_MAX_LENGTH = 120;
const SYSTEM_UI_TEXT_MAX_LENGTH = 300;

function normalizeUiText(value: unknown, maxLength: number): string {
  if (typeof value !== 'string') {
    return '';
  }
  const trimmed = value.trim();
  if (
    !trimmed ||
    [...trimmed].length > maxLength ||
    /[\u0000-\u001f\u007f-\u009f<>]/.test(trimmed)
  ) {
    return '';
  }
  return trimmed;
}

function normalizeLoginBackground(value: unknown): LoginBackgroundPreset {
  return typeof value === 'string' &&
    (LOGIN_BACKGROUND_PRESETS as readonly string[]).includes(value)
    ? (value as LoginBackgroundPreset)
    : 'default';
}

const SystemConfigContext = createContext<SystemConfigContextValue | null>(null);

export function normalizeSystemBranding(value?: Partial<SystemBranding> | null): SystemBranding {
  const name = typeof value?.name === 'string' ? value.name.trim() : '';
  const iconUrl = typeof value?.iconUrl === 'string' ? value.iconUrl.trim() : '';
  return {
    name: name || DEFAULT_SYSTEM_BRANDING.name,
    iconUrl: iconUrl || DEFAULT_SYSTEM_BRANDING.iconUrl,
    loginSubtitle: normalizeUiText(value?.loginSubtitle, SYSTEM_UI_TITLE_MAX_LENGTH),
    loginBackground: normalizeLoginBackground(value?.loginBackground),
    primaryColor: normalizeHexColor(value?.primaryColor),
    footerText: normalizeUiText(value?.footerText, SYSTEM_UI_TEXT_MAX_LENGTH),
    copyright: normalizeUiText(value?.copyright, SYSTEM_UI_TEXT_MAX_LENGTH),
    themeMode: normalizeThemeMode(value?.themeMode),
    showFooter: typeof value?.showFooter === 'boolean' ? value.showFooter : true
  };
}

export function applySystemBranding(branding: SystemBranding): void {
  if (typeof document === 'undefined') {
    return;
  }
  document.title = branding.name;
  const updateLinks = (selector: string, createRel: string): void => {
    const links = Array.from(document.querySelectorAll<HTMLLinkElement>(selector));
    if (links.length === 0) {
      const link = document.createElement('link');
      link.rel = createRel;
      link.href = branding.iconUrl;
      document.head.appendChild(link);
      return;
    }
    for (const link of links) {
      link.href = branding.iconUrl;
    }
  };
  updateLinks('link[rel~="icon"], link[rel="shortcut icon"]', 'icon');
  updateLinks('link[rel="apple-touch-icon"]', 'apple-touch-icon');
}

export interface SystemConfigProviderProps {
  children: ReactNode;
  loader: SystemBrandingLoader;
  initialBranding?: Partial<SystemBranding>;
}

export function SystemConfigProvider({
  children,
  loader,
  initialBranding
}: SystemConfigProviderProps): ReactElement {
  const [branding, setBranding] = useState<SystemBranding>(() =>
    normalizeSystemBranding(initialBranding)
  );
  const [loading, setLoading] = useState(initialBranding === undefined);

  const reload = useCallback(async (): Promise<SystemBranding> => {
    try {
      const loaded = normalizeSystemBranding(await loader());
      setBranding(loaded);
      applySystemBranding(loaded);
      return loaded;
    } catch {
      const fallback = normalizeSystemBranding(initialBranding);
      setBranding(fallback);
      applySystemBranding(fallback);
      return fallback;
    } finally {
      setLoading(false);
    }
  }, [initialBranding, loader]);

  useEffect(() => {
    const initial = normalizeSystemBranding(initialBranding);
    setBranding(initial);
    applySystemBranding(initial);
    void reload();
  }, [initialBranding, reload]);

  useEffect(() => {
    if (!loading) {
      useThemeStore
        .getState()
        .applySystemTheme(branding.themeMode, branding.primaryColor);
    }
  }, [branding.primaryColor, branding.themeMode, loading]);

  const value = useMemo<SystemConfigContextValue>(
    () => ({
      ...branding,
      loading,
      reload
    }),
    [branding, loading, reload]
  );

  return (
    <SystemConfigContext.Provider value={value}>{children}</SystemConfigContext.Provider>
  );
}

const fallbackReload = async (): Promise<SystemBranding> => DEFAULT_SYSTEM_BRANDING;

export function useSystemConfig(): SystemConfigContextValue {
  const value = useContext(SystemConfigContext);
  if (value !== null) {
    return value;
  }
  return {
    ...DEFAULT_SYSTEM_BRANDING,
    loading: false,
    reload: fallbackReload
  };
}
