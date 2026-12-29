import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { ReactElement, ReactNode } from 'react';

export interface SystemBranding {
  name: string;
  iconUrl: string;
}

export type SystemBrandingLoader = () => Promise<Partial<SystemBranding> | SystemBranding>;

export interface SystemConfigContextValue extends SystemBranding {
  loading: boolean;
  reload: () => Promise<SystemBranding>;
}

export const DEFAULT_SYSTEM_BRANDING: SystemBranding = {
  name: 'BrainID',
  iconUrl: '/ui-assets/BrainID.svg'
};

const SystemConfigContext = createContext<SystemConfigContextValue | null>(null);

export function normalizeSystemBranding(value?: Partial<SystemBranding> | null): SystemBranding {
  const name = typeof value?.name === 'string' ? value.name.trim() : '';
  const iconUrl = typeof value?.iconUrl === 'string' ? value.iconUrl.trim() : '';
  return {
    name: name || DEFAULT_SYSTEM_BRANDING.name,
    iconUrl: iconUrl || DEFAULT_SYSTEM_BRANDING.iconUrl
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
