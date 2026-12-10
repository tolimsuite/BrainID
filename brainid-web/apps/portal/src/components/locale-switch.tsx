import { GlobalOutlined } from '@ant-design/icons';
import { useLocale, useLocaleSwitcher, useTranslation } from '@brainid/site-i18n/react';
import { createStyles } from 'antd-style';
import type { ReactElement } from 'react';

const useStyles = createStyles(({ token }) => ({
  button: {
    position: 'fixed',
    right: token.paddingXL,
    bottom: token.paddingXL,
    zIndex: 10,
    display: 'inline-flex',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
    minWidth: 72,
    whiteSpace: 'nowrap',
    height: 28,
    padding: '0 10px',
    lineHeight: 1,
    border: `1px solid ${token.colorSplit}`,
    borderRadius: token.borderRadius,
    backgroundColor: token.colorBgContainer,
    color: token.colorText,
    fontSize: token.fontSize,
    boxShadow: token.boxShadowTertiary,
    cursor: 'pointer'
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
    <button
      type="button"
      className={styles.button}
      aria-label={t('app.language.switch')}
      onClick={() => {
        void switchLocale(nextLocale);
      }}
    >
      <GlobalOutlined />
      {label}
    </button>
  );
};
