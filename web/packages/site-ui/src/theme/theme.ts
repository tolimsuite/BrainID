import { theme as antdTheme } from 'antd';
import type { ThemeConfig } from 'antd';
import { create } from 'zustand';
import { createJSONStorage, persist } from 'zustand/middleware';

export type ThemeMode = 'light' | 'dark' | 'system';
export type ResolvedTheme = 'light' | 'dark';

function normalizeThemeMode(value: unknown): ThemeMode {
  return value === 'light' || value === 'dark' || value === 'system' ? value : 'system';
}

export const SITE_CHART_PALETTE: Record<ResolvedTheme, readonly string[]> = {
  light: ['#f07a28', '#5b7fa3', '#2f9e77', '#c4942b', '#8c6ab2', '#c15b68'],
  dark: ['#ff9d4d', '#7fa6c7', '#63c29b', '#d8b45b', '#b194d1', '#e2818d']
};

export const SITE_CHART_RAMP: Record<ResolvedTheme, readonly string[]> = {
  light: ['#fff2e8', '#ffd3b0', '#ffac68', '#e87522', '#a8520f'],
  dark: ['#36261a', '#684324', '#9a5f2c', '#cf833d', '#ffb374']
};

export const THEME_STORAGE_KEY = 'brainid-theme';

export interface ThemePreferenceState {
  mode: ThemeMode;
  setMode: (mode: ThemeMode) => void;
}

export const useThemeStore = create<ThemePreferenceState>()(
  persist(
    (set) => ({
      mode: 'system',
      setMode: (mode) => set({ mode })
    }),
    {
      name: THEME_STORAGE_KEY,
      storage: createJSONStorage(() => localStorage),
      partialize: (state) => ({ mode: state.mode }),
      merge: (persisted, current) => ({
        ...current,
        mode: normalizeThemeMode((persisted as { mode?: unknown } | undefined)?.mode)
      }),
      version: 1
    }
  )
);

const PALETTE = {
  light: {
    accent: '#ff7f16',
    accentHover: '#ff9d4d',
    accentActive: '#cc5f08',
    accentText: '#a8520f',
    accentTextHover: '#8f3d00',
    accentBg: '#fff2e8',
    accentBgHover: '#ffeadd',
    accentBorder: '#ffc99d',
    accentBorderHover: '#ffb67b',
    bg: '#f9f8f4',
    surface: '#ffffff',
    surfaceRaised: '#ffffff',
    surfaceSubtle: '#faf9f7',
    surfaceSunken: '#f4f2ee',
    text: 'rgba(20, 20, 19, 0.88)',
    textSecondary: 'rgba(20, 20, 19, 0.62)',
    textTertiary: 'rgba(20, 20, 19, 0.45)',
    textQuaternary: 'rgba(20, 20, 19, 0.3)',
    border: '#eae8e7',
    borderStrong: '#d8d4cf',
    borderSubtle: '#f0eeeb',
    fill: 'rgba(20, 20, 19, 0.06)',
    fillSecondary: 'rgba(20, 20, 19, 0.04)',
    fillTertiary: 'rgba(20, 20, 19, 0.06)',
    fillQuaternary: 'rgba(20, 20, 19, 0.02)',
    link: '#a8520f',
    linkHover: '#8f3d00',
    linkActive: '#783200',
    buttonText: '#1a120b',
    shadow: '0 2px 8px rgba(38, 28, 18, 0.05)',
    shadowSecondary: '0 8px 24px rgba(38, 28, 18, 0.08)'
  },
  dark: {
    accent: '#ff9d4d',
    accentHover: '#ffb47a',
    accentActive: '#ffd2a3',
    accentText: '#ffc08a',
    accentTextHover: '#ffd0a5',
    accentBg: '#3d2b1c',
    accentBgHover: '#4a3523',
    accentBorder: '#8f5e32',
    accentBorderHover: '#a97446',
    bg: '#141414',
    surface: '#1f1f1f',
    surfaceRaised: '#262626',
    surfaceSubtle: '#1a1a1a',
    surfaceSunken: '#262626',
    text: 'rgba(255, 255, 255, 0.85)',
    textSecondary: 'rgba(255, 255, 255, 0.65)',
    textTertiary: 'rgba(255, 255, 255, 0.45)',
    textQuaternary: 'rgba(255, 255, 255, 0.32)',
    border: 'rgba(255, 255, 255, 0.12)',
    borderStrong: 'rgba(255, 255, 255, 0.2)',
    borderSubtle: 'rgba(255, 255, 255, 0.08)',
    fill: 'rgba(255, 255, 255, 0.12)',
    fillSecondary: 'rgba(255, 255, 255, 0.08)',
    fillTertiary: 'rgba(255, 255, 255, 0.12)',
    fillQuaternary: 'rgba(255, 255, 255, 0.04)',
    link: '#ffc08a',
    linkHover: '#ffd0a5',
    linkActive: '#ffe1c1',
    buttonText: '#1a120b',
    shadow: '0 2px 8px rgba(0, 0, 0, 0.24)',
    shadowSecondary: '0 8px 24px rgba(0, 0, 0, 0.34)'
  }
} as const;

export function resolveThemeMode(mode: unknown, prefersDark: boolean): ResolvedTheme {
  const normalized = normalizeThemeMode(mode);
  if (normalized === 'system') {
    return prefersDark ? 'dark' : 'light';
  }
  return normalized;
}

export function getSiteThemeConfig(resolved: ResolvedTheme): ThemeConfig {
  const palette = PALETTE[resolved];
  const dark = resolved === 'dark';
  const fontFamily =
    'system-ui, -apple-system, BlinkMacSystemFont, "Segoe UI", "PingFang SC", "Microsoft YaHei", sans-serif';

  return {
    algorithm: dark ? antdTheme.darkAlgorithm : antdTheme.defaultAlgorithm,
    token: {
      colorPrimary: palette.accent,
      colorPrimaryHover: palette.accentHover,
      colorPrimaryActive: palette.accentActive,
      colorPrimaryText: palette.accentText,
      colorPrimaryTextHover: palette.accentTextHover,
      colorPrimaryTextActive: palette.accentTextHover,
      colorPrimaryBg: palette.accentBg,
      colorPrimaryBgHover: palette.accentBgHover,
      colorPrimaryBorder: palette.accentBorder,
      colorPrimaryBorderHover: palette.accentBorderHover,
      colorLink: palette.link,
      colorLinkHover: palette.linkHover,
      colorLinkActive: palette.linkActive,
      colorBgLayout: palette.bg,
      colorBgContainer: palette.surface,
      colorBgElevated: palette.surfaceRaised,
      colorBgSpotlight: dark ? '#f0ece5' : '#1a1816',
      colorBgMask: dark ? 'rgba(0, 0, 0, 0.58)' : 'rgba(20, 20, 19, 0.45)',
      colorText: palette.text,
      colorTextHeading: palette.text,
      colorTextSecondary: palette.textSecondary,
      colorTextTertiary: palette.textTertiary,
      colorTextQuaternary: palette.textQuaternary,
      colorTextDescription: palette.textSecondary,
      colorTextDisabled: palette.textTertiary,
      colorBorder: palette.border,
      colorBorderSecondary: palette.borderSubtle,
      colorSplit: palette.borderSubtle,
      colorFill: palette.fill,
      colorFillSecondary: palette.fillSecondary,
      colorFillTertiary: palette.fillTertiary,
      colorFillQuaternary: palette.fillQuaternary,
      colorBgTextHover: palette.fillSecondary,
      colorBgTextActive: palette.fill,
      fontFamily,
      fontSize: 14,
      fontFamilyCode: 'ui-monospace, SFMono-Regular, Menlo, Consolas, monospace',
      borderRadius: 10,
      borderRadiusLG: 16,
      borderRadiusSM: 8,
      borderRadiusXS: 6,
      controlHeight: 36,
      controlHeightSM: 32,
      controlHeightLG: 44,
      boxShadow: palette.shadow,
      boxShadowSecondary: palette.shadowSecondary,
      controlOutline: 'rgba(255, 127, 22, 0.18)',
      controlOutlineWidth: 2
    },
    components: {
      Button: {
        fontWeight: 500,
        primaryColor: palette.buttonText,
        solidTextColor: palette.buttonText,
        primaryShadow: '0 4px 12px rgba(255, 127, 22, 0.2)',
        defaultShadow: 'none',
        dangerShadow: 'none'
      },
      Card: {
        headerBg: 'transparent',
        actionsBg: 'transparent',
        headerHeight: 56,
        headerFontSize: 16,
        bodyPadding: 24,
        headerPadding: 24,
        headerFontSizeSM: 14,
        bodyPaddingSM: 16,
        headerPaddingSM: 16
      },
      Menu: {
        itemBg: 'transparent',
        subMenuItemBg: 'transparent',
        itemColor: palette.textSecondary,
        itemHoverColor: palette.text,
        itemHoverBg: palette.fillSecondary,
        itemSelectedColor: palette.accentText,
        itemSelectedBg: palette.accentBg,
        itemActiveBg: palette.fill,
        subMenuItemSelectedColor: palette.accentText,
        itemBorderRadius: 10,
        subMenuItemBorderRadius: 10,
        itemHeight: 40,
        groupTitleColor: palette.textTertiary,
        groupTitleFontSize: 12,
        itemMarginInline: 8,
        itemPaddingInline: 12
      },
      Table: {
        headerBg: palette.surfaceSunken,
        headerColor: palette.textSecondary,
        rowHoverBg: palette.surfaceSubtle,
        rowSelectedBg: palette.accentBg,
        rowSelectedHoverBg: palette.accentBgHover,
        borderColor: palette.borderSubtle,
        headerBorderRadius: 12,
        cellPaddingBlock: 12,
        cellPaddingInline: 16,
        cellPaddingBlockMD: 10,
        cellPaddingInlineMD: 12
      },
      Modal: {
        contentBg: palette.surface,
        headerBg: palette.surface,
        footerBg: palette.surface,
        titleColor: palette.text,
        titleFontSize: 18
      },
      Tabs: {
        inkBarColor: palette.accent,
        itemSelectedColor: palette.accentText,
        itemHoverColor: palette.accentTextHover,
        itemActiveColor: palette.accentText,
        titleFontSize: 14
      },
      Layout: {
        bodyBg: palette.bg,
        headerBg: palette.surface,
        siderBg: palette.bg
      },
      Tooltip: {
        colorBgSpotlight: dark ? '#f0ece5' : '#1a1816',
        colorTextLightSolid: dark ? '#1a1816' : '#ffffff'
      }
    }
  };
}
