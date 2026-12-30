import { AppstoreOutlined, UserOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { history } from '@@/core/history';
import { ThemeToggle } from '@brainid/site-ui';
import { createStyles } from 'antd-style';
import type { MouseEvent, ReactElement } from 'react';

import { Brand } from './brand';
import { LocaleSwitch } from './locale-switch';
import { UserMenu } from './user-menu';

const useStyles = createStyles(({ token, css }) => ({
  header: css({
    position: 'sticky',
    top: 0,
    zIndex: 20,
    borderBottom: '1px solid var(--brainid-border-subtle)',
    background: 'var(--brainid-glass)',
    backdropFilter: 'blur(16px)'
  }),
  headerInner: css({
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 16,
    width: '100%',
    maxWidth: 1240,
    height: 64,
    margin: '0 auto',
    padding: '0 24px',
    '@media (max-width: 767px)': {
      gap: 8,
      padding: '0 12px'
    }
  }),
  headerLeading: css({
    display: 'flex',
    alignItems: 'center',
    gap: 20,
    minWidth: 0,
    flex: 1,
    '@media (max-width: 767px)': {
      gap: 8
    }
  }),
  brand: css({
    '@media (max-width: 600px)': {
      '& > span': {
        display: 'none'
      }
    }
  }),
  nav: css({
    display: 'inline-flex',
    alignItems: 'center',
    gap: 4,
    padding: 4,
    border: '1px solid var(--brainid-border-subtle)',
    borderRadius: 'var(--brainid-radius-pill)',
    backgroundColor: 'var(--brainid-surface)',
    boxShadow: 'var(--brainid-shadow-sm)',
    '@media (max-width: 767px)': {
      padding: 3
    }
  }),
  navItem: css({
    display: 'inline-flex',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
    height: 34,
    padding: '0 16px',
    borderRadius: 'var(--brainid-radius-pill)',
    color: 'var(--brainid-text-secondary)',
    fontSize: 14,
    fontWeight: 500,
    lineHeight: 1,
    textDecoration: 'none',
    whiteSpace: 'nowrap',
    transition: `color ${token.motionDurationMid} ease, background-color ${token.motionDurationMid} ease`,
    '&:hover': {
      color: 'var(--brainid-text)',
      backgroundColor: 'var(--brainid-fill-subtle)'
    },
    '&:focus-visible': {
      outline: `2px solid ${token.colorPrimaryBorder}`,
      outlineOffset: 2
    },
    '@media (max-width: 767px)': {
      gap: 4,
      height: 30,
      padding: '0 10px',
      fontSize: 13
    }
  }),
  navItemActive: css({
    color: 'var(--brainid-accent-text)',
    backgroundColor: 'var(--brainid-accent-soft)',
    fontWeight: 600,
    '&:hover': {
      color: 'var(--brainid-accent-text)',
      backgroundColor: 'var(--brainid-accent-soft)'
    }
  }),
  navIcon: css({
    display: 'inline-flex',
    fontSize: 14,
    '@media (max-width: 767px)': {
      display: 'none'
    }
  }),
  headerActions: css({
    display: 'flex',
    alignItems: 'center',
    gap: 8,
    flex: 'none'
  })
}));

export type UcHeaderActiveKey = 'apps' | 'account';

export interface UcHeaderProps {
  activeKey?: UcHeaderActiveKey;
}

const NAV_ITEMS: ReadonlyArray<{
  key: UcHeaderActiveKey;
  path: string;
  labelKey: string;
  icon: ReactElement;
}> = [
  {
    key: 'account',
    path: '/account',
    labelKey: 'menu.account',
    icon: <UserOutlined aria-hidden="true" />
  },
  {
    key: 'apps',
    path: '/apps',
    labelKey: 'menu.apps',
    icon: <AppstoreOutlined aria-hidden="true" />
  }
];

export const UcHeader = ({ activeKey = 'account' }: UcHeaderProps): ReactElement => {
  const t = useTranslation();
  const { styles, cx } = useStyles();

  const navigate = (event: MouseEvent<HTMLAnchorElement>, path: string): void => {
    if (
      event.defaultPrevented ||
      event.button !== 0 ||
      event.metaKey ||
      event.ctrlKey ||
      event.shiftKey ||
      event.altKey
    ) {
      return;
    }
    event.preventDefault();
    history.push(path);
  };

  return (
    <header className={styles.header}>
      <div className={styles.headerInner}>
        <div className={styles.headerLeading}>
          <Brand className={styles.brand} />
          <nav className={styles.nav} aria-label={t('menu.navigation')}>
            {NAV_ITEMS.map((item) => {
              const active = activeKey === item.key;
              return (
                <a
                  key={item.key}
                  href={item.path}
                  className={cx(styles.navItem, active && styles.navItemActive)}
                  aria-current={active ? 'page' : undefined}
                  onClick={(event) => navigate(event, item.path)}
                >
                  <span className={styles.navIcon}>{item.icon}</span>
                  <span>{t(item.labelKey)}</span>
                </a>
              );
            })}
          </nav>
        </div>
        <div className={styles.headerActions}>
          <ThemeToggle />
          <LocaleSwitch inline compact />
          <UserMenu />
        </div>
      </div>
    </header>
  );
};

export default UcHeader;
