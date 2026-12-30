import {
  AppstoreOutlined,
  DesktopOutlined,
  HistoryOutlined,
  LinkOutlined,
  SafetyOutlined,
  UserOutlined
} from '@ant-design/icons';
import { useTranslation } from '@brainid/site-i18n/react';
import { useAuth } from '@brainid/site-authentication/react';
import { PageTransition, Reveal } from '@brainid/site-motion';
import { Menu, Skeleton } from 'antd';
import type { MenuProps } from 'antd';
import { useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { UcHeader } from '../../components/uc-header';
import { getPageQuery } from '../../utils';
import { AppsView } from '../apps/components/apps-view';
import { BaseView } from './components/base';
import { BindingView } from './components/bind';
import { DevicesView } from './components/devices';
import { LoginRecordsView } from './components/login-records';
import { SecurityView } from './components/security';
import {
  ACCOUNT_SETTINGS_ORDER,
  AccountSettingsStateKey,
  accountMenuLabelKey,
  readStateKey
} from './model';
import useStyles from './style';

const WIDE_SECTIONS = new Set<AccountSettingsStateKey>([
  AccountSettingsStateKey.apps,
  AccountSettingsStateKey.devices,
  AccountSettingsStateKey.loginRecords
]);

const MENU_ICONS: Record<AccountSettingsStateKey, ReactElement> = {
  [AccountSettingsStateKey.apps]: <AppstoreOutlined aria-hidden="true" />,
  [AccountSettingsStateKey.base]: <UserOutlined aria-hidden="true" />,
  [AccountSettingsStateKey.bind]: <LinkOutlined aria-hidden="true" />,
  [AccountSettingsStateKey.security]: <SafetyOutlined aria-hidden="true" />,
  [AccountSettingsStateKey.devices]: <DesktopOutlined aria-hidden="true" />,
  [AccountSettingsStateKey.loginRecords]: <HistoryOutlined aria-hidden="true" />
};

export const AccountPage = (): ReactElement => {
  const t = useTranslation();
  const { styles, cx } = useStyles();
  const { currentUser, loading, refresh } = useAuth();
  const [selectKey, setSelectKey] = useState<AccountSettingsStateKey>(readStateKey);
  const [mode, setMode] = useState<'inline' | 'horizontal'>('inline');
  const dom = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    if (
      window.location.pathname === '/apps' ||
      window.location.pathname.startsWith('/apps/')
    ) {
      return;
    }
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

  const menu: MenuProps['items'] = ACCOUNT_SETTINGS_ORDER.map((key) => ({
    key,
    icon: MENU_ICONS[key],
    label: t(accountMenuLabelKey(key))
  }));

  const currentLabel = t(accountMenuLabelKey(selectKey));
  const isWide = WIDE_SECTIONS.has(selectKey);

  const selectSection = (key: string): void => {
    const next = key as AccountSettingsStateKey;
    setSelectKey(next);
    window.history.replaceState(null, '', `/account?type=${next}`);
  };

  const renderChildren = (): ReactElement | null => {
    switch (selectKey) {
      case AccountSettingsStateKey.apps:
        return <AppsView />;
      case AccountSettingsStateKey.base:
        return loading ? (
          <Skeleton active paragraph={{ rows: 8 }} />
        ) : (
          <BaseView user={currentUser} onRefresh={refresh} />
        );
      case AccountSettingsStateKey.security:
        return loading ? (
          <Skeleton active paragraph={{ rows: 8 }} />
        ) : (
          <SecurityView user={currentUser} onRefresh={refresh} />
        );
      case AccountSettingsStateKey.bind:
        return <BindingView />;
      case AccountSettingsStateKey.devices:
        return <DevicesView />;
      case AccountSettingsStateKey.loginRecords:
        return <LoginRecordsView />;
      default:
        return null;
    }
  };

  return (
    <div className={styles.page}>
      <UcHeader activeKey="account" />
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
                onClick={({ key }) => selectSection(key)}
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
            <PageTransition
              className={cx(styles.contentBody, isWide && styles.contentBodyWide)}
              transitionKey={selectKey}
            >
              {renderChildren()}
            </PageTransition>
          </section>
        </div>
      </main>
    </div>
  );
};

export default AccountPage;
