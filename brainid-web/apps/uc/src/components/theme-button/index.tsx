import { MoonIcon, SunIcon } from 'lucide-react';

import { Button, useTheme } from '@brainid/share-ui';

import { useI18n } from '../../i18n';

export function ThemeButton() {
  const { t } = useI18n();
  const { resolvedTheme, setTheme } = useTheme();
  const dark = resolvedTheme === 'dark';
  const label = dark ? t('header.switchToLight') : t('header.switchToDark');

  return (
    <Button
      type="button"
      variant="ghost"
      size="icon-sm"
      aria-label={label}
      title={label}
      onClick={() => setTheme(dark ? 'light' : 'dark')}
    >
      {dark ? (
        <SunIcon className="size-4" aria-hidden />
      ) : (
        <MoonIcon className="size-4" aria-hidden />
      )}
    </Button>
  );
}
