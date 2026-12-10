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
    try {
      await logout();
    } catch {
      // A failed server logout falls through to the sign-in page anyway.
    }
    window.location.replace('/login');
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
