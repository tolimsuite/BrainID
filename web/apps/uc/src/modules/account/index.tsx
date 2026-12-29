import { LinkOutlined, SafetyOutlined, UserOutlined } from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { useAuth } from '@brainid/site-authentication/react';
import { PageTransition, Reveal } from '@brainid/site-motion';
import { ThemeToggle } from '@brainid/site-ui';
import { Menu, Skeleton } from 'antd';
import type { MenuProps } from 'antd';
import { useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { Brand } from '../../components/brand';
import { LocaleSwitch } from '../../components/locale-switch';
import { UserMenu } from '../../components/user-menu';
import { getPageQuery } from '../../utils';
import { BaseView } from './components/base';
import { BindingView } from './components/bind';
import { SecurityView } from './components/security';
import { AccountSettingsStateKey } from './model';
import useStyles from './style';

function readStateKey(): AccountSettingsStateKey {
  const { type } = getPageQuery();
  if (type === AccountSettingsStateKey.security || type === AccountSettingsStateKey.bind) {
    return type;
  }
  return AccountSettingsStateKey.base;
}

export const AccountPage = (): ReactElement => {
  const t = useTranslation();
  const { styles } = useStyles();
  const { currentUser, loading, refresh } = useAuth();
  const [selectKey, setSelectKey] = useState<AccountSettingsStateKey>(readStateKey);
  const [mode, setMode] = useState<'inline' | 'horizontal'>('inline');
  const dom = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    if (getPageQuery().type !== selectKey) {
      window.history.replaceState(null, '', `?type=${selectKey}`);
    }
  }, []);

  useEffect(() => {
    const resize = (): void => {
      if (!dom.current) {
        return;
      }
      const { offsetWidth } = dom.current;
      let nextMode: 'inline' | 'horizontal' = 'inline';
      if ((offsetWidth < 641 && offsetWidth > 400) || window.innerWidth < 1024) {
        nextMode = 'horizontal';
      }
      setMode(nextMode);
    };
    window.addEventListener('resize', resize);
    resize();
    return () => {
      window.removeEventListener('resize', resize);
    };
  }, []);

  const menu: MenuProps['items'] = [
    {
      key: AccountSettingsStateKey.base,
      icon: <UserOutlined aria-hidden="true" />,
      label: t(`page.account.menu.${AccountSettingsStateKey.base}`)
    },
    {
      key: AccountSettingsStateKey.security,
      icon: <SafetyOutlined aria-hidden="true" />,
      label: t(`page.account.menu.${AccountSettingsStateKey.security}`)
    },
    {
      key: AccountSettingsStateKey.bind,
      icon: <LinkOutlined aria-hidden="true" />,
      label: t(`page.account.menu.${AccountSettingsStateKey.bind}`)
    }
  ];

  const currentLabel = t(`page.account.menu.${selectKey}`);

  const renderChildren = (): ReactElement | null => {
    if (loading) {
      return <Skeleton active paragraph={{ rows: 8 }} />;
    }
    switch (selectKey) {
      case AccountSettingsStateKey.base:
        return <BaseView user={currentUser} onRefresh={refresh} />;
      case AccountSettingsStateKey.security:
        return <SecurityView user={currentUser} onRefresh={refresh} />;
      case AccountSettingsStateKey.bind:
        return <BindingView />;
      default:
        return null;
    }
  };

  return (
    <div className={styles.page}>
      <header className={styles.header}>
        <div className={styles.headerInner}>
          <Brand />
          <div className={styles.headerActions}>
            <ThemeToggle />
            <LocaleSwitch inline compact />
            <UserMenu />
          </div>
        </div>
      </header>
      <main className={styles.shell}>
        <Reveal className={styles.heading}>
          <h1 className={styles.title}>{t('menu.account')}</h1>
          <p className={styles.description}>{t('page.account.description')}</p>
        </Reveal>
        <div className={styles.main} ref={dom}>
          <aside className={styles.navPanel}>
            <Reveal delay={0.04}>
              <Menu
                className={styles.navMenu}
                style={{ borderInlineEnd: 0 }}
                mode={mode}
                disabledOverflow={mode === 'horizontal'}
                selectedKeys={[selectKey]}
                onClick={({ key }) => {
                  setSelectKey(key as AccountSettingsStateKey);
                  window.history.replaceState(null, '', `?type=${key}`);
                }}
                items={menu}
              />
            </Reveal>
          </aside>
          <section className={styles.contentPanel} aria-labelledby="account-section-title">
            <Reveal className={styles.contentHeader} delay={0.06}>
              <h2 className={styles.sectionTitle} id="account-section-title">
                {currentLabel}
              </h2>
            </Reveal>
            <PageTransition className={styles.contentBody} transitionKey={selectKey}>
              {renderChildren()}
            </PageTransition>
          </section>
        </div>
      </main>
    </div>
  );
};

export default AccountPage;
