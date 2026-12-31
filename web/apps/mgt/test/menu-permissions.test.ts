import { describe, expect, it } from 'vitest';

import {
  buildMenuData,
  hasRoutePermission,
  resolveRoutePermission
} from '../src/layouts/menu';

function collectPaths(items: Array<{ path?: string; children?: unknown }>): string[] {
  const paths: string[] = [];
  for (const item of items) {
    if (item.path) {
      paths.push(item.path);
    }
    if (Array.isArray(item.children)) {
      paths.push(...collectPaths(item.children as Array<{ path?: string; children?: unknown }>));
    }
  }
  return paths;
}

describe('route permissions', () => {
  it('resolves the permission required by each console route', () => {
    expect(resolveRoutePermission('/dashboard')).toBe('dashboard:view');
    expect(resolveRoutePermission('/account/user/detail')).toBe('account:user:view');
    expect(resolveRoutePermission('/account/user-group')).toBe('account:user_group:view');
    expect(resolveRoutePermission('/account/identity-source')).toBe(
      'account:identity_source:view'
    );
    expect(resolveRoutePermission('/app/list')).toBe('app:view');
    expect(resolveRoutePermission('/app/access-request')).toBe('app:access_request:view');
    expect(resolveRoutePermission('/audit')).toBe('audit:view');
    expect(resolveRoutePermission('/authn/mfa')).toBe('authn:view');
    expect(resolveRoutePermission('/monitor/session')).toBe('session:view');
    expect(resolveRoutePermission('/security/setting')).toEqual([
      'security:setting:view',
      'authn:view'
    ]);
    expect(resolveRoutePermission('/app/create')).toBe('app:manage');
    expect(resolveRoutePermission('/security/password-policy')).toBe(
      'security:password_policy:view'
    );
    expect(resolveRoutePermission('/security/administrator')).toBe(
      'security:administrator:view'
    );
    expect(resolveRoutePermission('/security/role')).toBe('security:administrator:view');
    expect(resolveRoutePermission('/setting/system')).toBe('setting:view');
    expect(resolveRoutePermission('/reset-password')).toBeUndefined();
    expect(resolveRoutePermission('/403')).toBeUndefined();
  });

  it('accepts any permission in a route permission list', () => {
    expect(hasRoutePermission(['security:setting:view', 'authn:view'], () => false)).toBe(false);
    expect(
      hasRoutePermission(['security:setting:view', 'authn:view'], (code) => code === 'authn:view')
    ).toBe(true);
    expect(hasRoutePermission(undefined, () => false)).toBe(true);
  });

  it('shows the security settings entry when only authn permission is granted', () => {
    const menu = buildMenuData(
      (key) => key,
      (code) => code === 'authn:view'
    );
    const paths = collectPaths(menu);
    expect(paths).toContain('/security/setting');
    expect(paths).not.toContain('/security/administrator');
  });

  it('hides menu entries and empty groups without permission', () => {
    const translate = (key: string) => key;
    const menu = buildMenuData(
      translate,
      (code) =>
        code === 'app:view' ||
        code === 'app:access_request:view' ||
        code === 'account:user:view'
    );
    const paths = collectPaths(menu);

    expect(paths).toContain('/app/list');
    expect(paths).toContain('/app/access-request');
    expect(paths).not.toContain('/app/create');
    expect(paths).toContain('/account/user');
    expect(
      collectPaths(
        buildMenuData(translate, (code) => code === 'app:view')
      )
    ).not.toContain('/app/access-request');
    expect(paths).not.toContain('/account/user-group');
    expect(paths).not.toContain('/account/identity-source');
    expect(paths).not.toContain('/dashboard');
    expect(paths).not.toContain('/audit');
    expect(paths).not.toContain('/security');
    expect(paths).not.toContain('/setting');
    expect(menu.some((item) => item.path === '/account')).toBe(true);
  });
});
