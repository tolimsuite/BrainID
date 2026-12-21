import { useTranslation } from '@brainid/site-i18n/react';
import { useAuth } from '@brainid/site-authentication/react';
import { PageContainer } from '@brainid/site-ui';
import { GridContent } from '@ant-design/pro-components';
import { Menu, Skeleton } from 'antd';
import type { MenuProps } from 'antd';
import { useEffect, useRef, useState } from 'react';
import type { ReactElement } from 'react';

import { Brand } from '../../components/brand';
import { UserMenu } from '../../components/user-menu';
import { getPageQuery } from '../../utils';
import { BaseView } from './components/base';
import { BindingView } from './components/bind';
import { SecurityView } from './components/security';
import { AccountSettingsStateKey } from './model';
import useStyles from './style';

const prefixCls = 'account';

function readStateKey(): AccountSettingsStateKey {
  const { type } = getPageQuery();
  if (type === AccountSettingsStateKey.security || type === AccountSettingsStateKey.bind) {
    return type;
  }
  return AccountSettingsStateKey.base;
}

export const AccountPage = (): ReactElement => {
  const t = useTranslation();
  const { wrapSSR, hashId } = useStyles(prefixCls);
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
      if (offsetWidth < 641 && offsetWidth > 400) {
        nextMode = 'horizontal';
      }
      if (window.innerWidth < 768 && offsetWidth > 400) {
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
    AccountSettingsStateKey.base,
    AccountSettingsStateKey.security,
    AccountSettingsStateKey.bind
  ].map((key) => ({ key, label: t(`page.account.menu.${key}`) }));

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

  return wrapSSR(
    <div className={`${prefixCls} ${hashId}`}>
      <div className={`${prefixCls}-header ${hashId}`}>
        <Brand />
        <UserMenu />
      </div>
      <PageContainer title={t('menu.account')}>
        <GridContent>
          <div
            className={`${prefixCls}-main ${hashId}`}
            ref={(ref) => {
              dom.current = ref;
            }}
          >
            <div className={`${prefixCls}-left ${hashId}`}>
              <Menu
                mode={mode}
                selectedKeys={[selectKey]}
                onClick={({ key }) => {
                  setSelectKey(key as AccountSettingsStateKey);
                  window.history.replaceState(null, '', `?type=${key}`);
                }}
                items={menu}
              />
            </div>
            <div className={`${prefixCls}-right ${hashId}`}>
              <div className={`${prefixCls}-body ${hashId}`}>
                <div className={`${prefixCls}-right-title ${hashId}`}>{currentLabel}</div>
                {renderChildren()}
              </div>
            </div>
          </div>
        </GridContent>
      </PageContainer>
    </div>
  );
};

export default AccountPage;
