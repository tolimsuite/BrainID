import { useLocale, useLocaleSwitcher, useTranslation } from '@brainid/site-i18n/react';
import { Button, Tooltip } from 'antd';
import { Globe } from 'lucide-react';
import { createStyles } from 'antd-style';
import type { ReactElement } from 'react';

const useStyles = createStyles(({ token }) => ({
  switchButton: {
    position: 'fixed',
    right: token.paddingXL,
    bottom: token.paddingXL,
    zIndex: 10
  },
  inlineButton: {
    position: 'static'
  }
}));

export interface LocaleSwitchProps {
  inline?: boolean;
  compact?: boolean;
}

export const LocaleSwitch = ({ inline = false, compact = false }: LocaleSwitchProps): ReactElement => {
  const t = useTranslation();
  const locale = useLocale();
  const switchLocale = useLocaleSwitcher();
  const { styles, cx } = useStyles();

  const nextLocale = locale === 'zh-CN' ? 'en-US' : 'zh-CN';
  const label = nextLocale === 'zh-CN' ? '中文' : 'EN';

  return (
    <Tooltip title={t('app.language.switch')}>
      <Button
        type="text"
        className={cx(styles.switchButton, inline && styles.inlineButton)}
        icon={<Globe aria-hidden="true" size={18} strokeWidth={1.8} />}
        shape={compact ? 'circle' : 'round'}
        aria-label={t('app.language.switch')}
        onClick={() => {
          void switchLocale(nextLocale);
        }}
      >
        {compact ? null : label}
      </Button>
    </Tooltip>
  );
};
