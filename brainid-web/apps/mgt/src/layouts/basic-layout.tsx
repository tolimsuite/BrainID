import { useTranslation } from '@brainid/site-i18n/react';
import { useAuth } from '@brainid/site-authentication/react';
import { PageLoading } from '@brainid/site-ui';
import { ProLayout } from '@ant-design/pro-components';
import { message } from 'antd';
import { Outlet, useLocation } from '@@/exports';
import { history } from '@@/core/history';
import { useMemo } from 'react';
import type { ReactElement } from 'react';

import { UserMenu } from '../components/user-menu';
import { buildMenuData } from './menu';

export const BasicLayout = (): ReactElement => {
  const t = useTranslation();
  const { currentUser, loading, logout } = useAuth();
  const { pathname } = useLocation();
  const menuData = useMemo(() => buildMenuData(t), [t]);
  const name = currentUser?.fullName || currentUser?.username || '';

  const handleLogout = async (): Promise<void> => {
    let logoutUrl: string | undefined;
    try {
      logoutUrl = await logout();
    } catch {
      // A failed server logout still leaves the local session; fall back to the SSO entry point.
    }
    window.location.replace(logoutUrl ?? '/oauth2/authorization/mgt');
  };

  return (
    <ProLayout
      layout="mix"
      navTheme="light"
      title={t('app.brand')}
      logo="/ui-assets/BrainID.svg"
      fixSiderbar
      fixedHeader
      siderWidth={215}
      location={{ pathname }}
      route={{ routes: menuData }}
      menuItemRender={(item, dom) => (
        <a
          href={item.path}
          onClick={(event) => {
            event.preventDefault();
            if (item.path) {
              history.push(item.path);
            }
          }}
        >
          {dom}
        </a>
      )}
      avatarProps={{
        render: () => <UserMenu />
      }}
    >
      {loading ? <PageLoading /> : <Outlet />}
    </ProLayout>
  );
};

export default BasicLayout;
