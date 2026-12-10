import {
  AppstoreOutlined,
  AuditOutlined,
  HomeOutlined,
  MonitorOutlined,
  SafetyCertificateOutlined,
  SettingOutlined,
  SmileOutlined,
  TeamOutlined,
  VerifiedOutlined
} from '@ant-design/icons';
import type { MenuDataItem } from '@ant-design/pro-components';
import type { ReactNode } from 'react';

interface MenuNode {
  path: string;
  name: string;
  icon?: ReactNode;
  children?: MenuNode[];
}

const MENU: MenuNode[] = [
  { path: '/welcome', name: 'menu.welcome', icon: <SmileOutlined /> },
  { path: '/dashboard', name: 'menu.dashboard', icon: <HomeOutlined /> },
  {
    path: '/account',
    name: 'menu.account',
    icon: <TeamOutlined />,
    children: [
      { path: '/account/user', name: 'menu.account.user' },
      { path: '/account/user-group', name: 'menu.account.user-group' },
      { path: '/account/identity-source', name: 'menu.account.identity-source' }
    ]
  },
  {
    path: '/authn',
    name: 'menu.authn',
    icon: <VerifiedOutlined />,
    children: [{ path: '/authn/identity_provider', name: 'menu.authn.identity-provider' }]
  },
  {
    path: '/app',
    name: 'menu.app',
    icon: <AppstoreOutlined />,
    children: [
      { path: '/app/list', name: 'menu.app.list' },
      { path: '/app/group', name: 'menu.app.group' }
    ]
  },
  { path: '/audit', name: 'menu.audit', icon: <AuditOutlined /> },
  {
    path: '/security',
    name: 'menu.security',
    icon: <SafetyCertificateOutlined />,
    children: [
      { path: '/security/setting', name: 'menu.security.setting' },
      { path: '/security/password-policy', name: 'menu.security.password-policy' },
      { path: '/security/administrator', name: 'menu.security.administrator' }
    ]
  },
  {
    path: '/setting',
    name: 'menu.setting',
    icon: <SettingOutlined />,
    children: [
      { path: '/setting/message', name: 'menu.setting.message' },
      { path: '/setting/geoip', name: 'menu.setting.geoip' },
      { path: '/setting/storage', name: 'menu.setting.storage' }
    ]
  },
  {
    path: '/monitor',
    name: 'menu.monitor',
    icon: <MonitorOutlined />,
    children: [{ path: '/monitor/session', name: 'menu.monitor.session' }]
  }
];

export function buildMenuData(translate: (key: string) => string): MenuDataItem[] {
  const convert = (nodes: MenuNode[]): MenuDataItem[] =>
    nodes.map((node) => ({
      path: node.path,
      name: translate(node.name),
      icon: node.icon,
      children: node.children ? convert(node.children) : undefined
    }));
  return convert(MENU);
}

export function findMenuNameKey(pathname: string): string | undefined {
  const walk = (nodes: MenuNode[]): string | undefined => {
    for (const node of nodes) {
      if (node.path === pathname) {
        return node.name;
      }
      if (node.children) {
        const found = walk(node.children);
        if (found) {
          return found;
        }
      }
    }
    return undefined;
  };
  return walk(MENU);
}
