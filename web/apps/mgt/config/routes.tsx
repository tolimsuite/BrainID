import {
  AppstoreOutlined,
  AuditOutlined,
  HomeOutlined,
  MonitorOutlined,
  SafetyCertificateOutlined,
  SafetyOutlined,
  SettingOutlined,
  TeamOutlined,
  VerifiedOutlined
} from '@ant-design/icons';
import React from 'react';
import type { ReactNode } from 'react';

export interface AppRoute {
  path?: string;
  component?: string;
  redirect?: string;
  name?: string;
  icon?: ReactNode;
  hideInMenu?: boolean;
  routes?: AppRoute[];
}

const routes: AppRoute[] = [
  { path: '/reset-password', component: '@/modules/reset-password' },
  { path: '/403', component: '@/modules/error/forbidden' },
  {
    path: '/',
    component: '@/layouts/basic-layout',
    routes: [
      { path: '/', redirect: '/dashboard' },
      {
        path: '/dashboard',
        name: 'menu.dashboard',
        icon: <HomeOutlined />,
        component: '@/modules/dashboard'
      },
      {
        path: '/account',
        name: 'menu.account',
        icon: <TeamOutlined />,
        routes: [
          { path: '/account', redirect: '/account/user' },
          {
            path: '/account/user',
            name: 'menu.account.user',
            component: '@/modules/account/user-list'
          },
          {
            path: '/account/user/detail',
            hideInMenu: true,
            name: 'menu.account.user.detail',
            component: '@/modules/account/user-detail'
          },
          {
            path: '/account/user-group',
            name: 'menu.account.user-group',
            component: '@/modules/account/user-group-list'
          },
          {
            path: '/account/user-group/detail',
            hideInMenu: true,
            name: 'menu.account.user-group.detail',
            component: '@/modules/account/user-group-detail'
          },
          {
            path: '/account/identity-source',
            name: 'menu.account.identity-source',
            component: '@/modules/account/identity-source-list'
          },
          {
            path: '/account/identity-source/detail',
            hideInMenu: true,
            name: 'menu.account.identity-source.detail',
            component: '@/modules/account/identity-source-detail'
          }
        ]
      },
      {
        path: '/authn',
        name: 'menu.authn',
        icon: <VerifiedOutlined />,
        routes: [
          { path: '/authn', redirect: '/authn/identity-provider' },
          {
            path: '/authn/identity-provider',
            name: 'menu.authn.identity-provider',
            component: '@/modules/authn/identity-provider'
          },
          {
            path: '/authn/mfa',
            name: 'menu.authn.mfa',
            icon: <SafetyOutlined />,
            component: '@/modules/authn/mfa'
          },
          {
            path: '/authn/authentication-policy',
            hideInMenu: true,
            redirect: '/security/setting?tab=authentication_policy'
          }
        ]
      },
      {
        path: '/app',
        name: 'menu.app',
        icon: <AppstoreOutlined />,
        routes: [
          { path: '/app', redirect: '/app/list' },
          {
            path: '/app/list',
            name: 'menu.app.list',
            component: '@/modules/app/app-list'
          },
          {
            path: '/app/create',
            name: 'menu.app.create',
            component: '@/modules/app/app-create'
          },
          {
            path: '/app/list/detail',
            hideInMenu: true,
            name: 'menu.app.list.detail',
            component: '@/modules/app/app-detail'
          },
          {
            path: '/app/group',
            name: 'menu.app.group',
            component: '@/modules/app/app-group'
          }
        ]
      },
      {
        path: '/audit',
        name: 'menu.audit',
        icon: <AuditOutlined />,
        component: '@/modules/audit'
      },
      {
        path: '/monitor/session',
        name: 'menu.session',
        icon: <MonitorOutlined />,
        component: '@/modules/monitor/session'
      },
      {
        path: '/security',
        name: 'menu.security',
        icon: <SafetyCertificateOutlined />,
        routes: [
          { path: '/security', redirect: '/security/setting' },
          {
            path: '/security/setting',
            name: 'menu.security.setting',
            component: '@/modules/security/setting'
          },
          {
            path: '/security/password-policy',
            name: 'menu.security.password-policy',
            component: '@/modules/security/password-policy'
          },
          {
            path: '/security/administrator',
            name: 'menu.security.administrator',
            component: '@/modules/security/administrator'
          }
        ]
      },
      {
        path: '/setting',
        name: 'menu.setting',
        icon: <SettingOutlined />,
        routes: [
          { path: '/setting', redirect: '/setting/message' },
          {
            path: '/setting/message',
            name: 'menu.setting.message',
            component: '@/modules/setting/message'
          },
          {
            path: '/setting/geoip',
            name: 'menu.setting.geoip',
            component: '@/modules/setting/geoip'
          },
          {
            path: '/setting/storage',
            name: 'menu.setting.storage',
            component: '@/modules/setting/storage'
          },
          {
            path: '/setting/system',
            name: 'menu.setting.system',
            component: '@/modules/setting/system'
          }
        ]
      }
    ]
  },
  { path: '*', component: '@/modules/error/not-found' }
];

export default routes;
