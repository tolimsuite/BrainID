import {
  AppstoreOutlined,
  AuditOutlined,
  HomeOutlined,
  KeyOutlined,
  MonitorOutlined,
  SafetyCertificateOutlined,
  SafetyOutlined,
  SettingOutlined,
  TeamOutlined,
  VerifiedOutlined
} from '@ant-design/icons';
import React from 'react';
import type { ReactNode } from 'react';

export type RoutePermission = string | string[];

export interface AppRoute {
  path?: string;
  component?: string;
  redirect?: string;
  name?: string;
  icon?: ReactNode;
  hideInMenu?: boolean;
  permission?: RoutePermission;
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
        permission: 'dashboard:view',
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
            permission: 'account:user:view',
            component: '@/modules/account/user-list'
          },
          {
            path: '/account/user/detail',
            hideInMenu: true,
            name: 'menu.account.user.detail',
            permission: 'account:user:view',
            component: '@/modules/account/user-detail'
          },
          {
            path: '/account/user-group',
            name: 'menu.account.user-group',
            permission: 'account:user_group:view',
            component: '@/modules/account/user-group-list'
          },
          {
            path: '/account/user-group/detail',
            hideInMenu: true,
            name: 'menu.account.user-group.detail',
            permission: 'account:user_group:view',
            component: '@/modules/account/user-group-detail'
          },
          {
            path: '/account/identity-source',
            name: 'menu.account.identity-source',
            permission: 'account:identity_source:view',
            component: '@/modules/account/identity-source-list'
          },
          {
            path: '/account/identity-source/detail',
            hideInMenu: true,
            name: 'menu.account.identity-source.detail',
            permission: 'account:identity_source:view',
            component: '@/modules/account/identity-source-detail'
          },
          {
            path: '/account/position',
            name: 'menu.account.position',
            permission: 'account:position:view',
            component: '@/modules/account/position'
          },
          {
            path: '/account/custom-field',
            name: 'menu.account.custom-field',
            permission: 'account:custom_field:view',
            component: '@/modules/account/custom-field'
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
            permission: 'authn:view',
            component: '@/modules/authn/identity-provider'
          },
          {
            path: '/authn/mfa',
            name: 'menu.authn.mfa',
            icon: <SafetyOutlined />,
            permission: 'authn:view',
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
            permission: 'app:view',
            component: '@/modules/app/app-list'
          },
          {
            path: '/app/create',
            name: 'menu.app.create',
            permission: 'app:manage',
            component: '@/modules/app/app-create'
          },
          {
            path: '/app/list/detail',
            hideInMenu: true,
            name: 'menu.app.list.detail',
            permission: 'app:view',
            component: '@/modules/app/app-detail'
          },
          {
            path: '/app/group',
            name: 'menu.app.group',
            permission: 'app:view',
            component: '@/modules/app/app-group'
          },
          {
            path: '/app/access-request',
            name: 'menu.app.access_request',
            permission: 'app:access_request:view',
            component: '@/modules/app/app-access-request'
          }
        ]
      },
      {
        path: '/audit',
        name: 'menu.audit',
        icon: <AuditOutlined />,
        permission: 'audit:view',
        component: '@/modules/audit'
      },
      {
        path: '/monitor/session',
        name: 'menu.session',
        icon: <MonitorOutlined />,
        permission: 'session:view',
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
            permission: ['security:setting:view', 'authn:view'],
            component: '@/modules/security/setting'
          },
          {
            path: '/security/password-policy',
            name: 'menu.security.password-policy',
            permission: 'security:password_policy:view',
            component: '@/modules/security/password-policy'
          },
          {
            path: '/security/administrator',
            name: 'menu.security.administrator',
            permission: 'security:administrator:view',
            component: '@/modules/security/administrator'
          },
          {
            path: '/security/role',
            name: 'menu.security.role',
            icon: <KeyOutlined />,
            permission: 'security:administrator:view',
            component: '@/modules/security/role'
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
            permission: 'setting:view',
            component: '@/modules/setting/message'
          },
          {
            path: '/setting/geoip',
            name: 'menu.setting.geoip',
            permission: 'setting:view',
            component: '@/modules/setting/geoip'
          },
          {
            path: '/setting/storage',
            name: 'menu.setting.storage',
            permission: 'setting:view',
            component: '@/modules/setting/storage'
          },
          {
            path: '/setting/system',
            name: 'menu.setting.system',
            permission: 'setting:view',
            component: '@/modules/setting/system'
          }
        ]
      }
    ]
  },
  { path: '*', component: '@/modules/error/not-found' }
];

export default routes;
