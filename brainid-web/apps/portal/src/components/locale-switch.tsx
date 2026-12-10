import { GlobalOutlined } from '@ant-design/icons';
import { useLocale, useLocaleSwitcher, useTranslation } from '@brainid/site-i18n/react';
import { Button } from 'antd';
import { createStyles } from 'antd-style';
import type { ReactElement } from 'react';

const useStyles = createStyles(({ token }) => ({
  switchButton: {
    position: 'fixed',
    right: token.paddingXL,
    bottom: token.paddingXL,
    zIndex: 10
  }
}));

export const LocaleSwitch = (): ReactElement => {
  const t = useTranslation();
  const locale = useLocale();
  const switchLocale = useLocaleSwitcher();
  const { styles } = useStyles();

  const nextLocale = locale === 'zh-CN' ? 'en-US' : 'zh-CN';
  const label = nextLocale === 'zh-CN' ? '中文' : 'EN';

  return (
    <Button
      className={styles.switchButton}
      icon={<GlobalOutlined />}
      shape="round"
      aria-label={t('app.language.switch')}
      onClick={() => {
        void switchLocale(nextLocale);
      }}
    >
      {label}
    </Button>
  );
};
