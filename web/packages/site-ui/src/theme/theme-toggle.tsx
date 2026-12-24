import { useTranslation } from '@brainid/site-i18n/react';
import { Button, Dropdown, Tooltip } from 'antd';
import type { MenuProps } from 'antd';
import classNames from 'classnames';
import { Monitor, Moon, Sun } from 'lucide-react';
import type { ReactElement } from 'react';

import { useThemeStore } from './theme';
import type { ThemeMode } from './theme';

const OPTION_ICONS: Record<ThemeMode, ReactElement> = {
  light: <Sun size={16} strokeWidth={1.8} aria-hidden="true" />,
  dark: <Moon size={16} strokeWidth={1.8} aria-hidden="true" />,
  system: <Monitor size={16} strokeWidth={1.8} aria-hidden="true" />
};

export interface ThemeToggleProps {
  className?: string;
}

export function ThemeToggle({ className }: ThemeToggleProps): ReactElement {
  const t = useTranslation();
  const mode = useThemeStore((state) => state.mode);
  const setMode = useThemeStore((state) => state.setMode);
  const ModeIcon = mode === 'light' ? Sun : mode === 'dark' ? Moon : Monitor;
  const items: MenuProps['items'] = (['light', 'dark', 'system'] as const).map((option) => ({
    key: option,
    icon: OPTION_ICONS[option],
    label: t(`component.theme.${option}`)
  }));

  return (
    <Tooltip title={t('component.theme.switch')}>
      <Dropdown
        trigger={['click']}
        menu={{
          items,
          selectable: true,
          selectedKeys: [mode],
          onClick: ({ key }) => {
            setMode(key as ThemeMode);
          }
        }}
      >
        <Button
          type="text"
          shape="circle"
          className={classNames('brainid-theme-toggle', className)}
          aria-label={t('component.theme.switch')}
          icon={<ModeIcon size={18} strokeWidth={1.8} aria-hidden="true" />}
        />
      </Dropdown>
    </Tooltip>
  );
}
