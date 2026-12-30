import { describe, expect, it } from 'vitest';

import { buildMenuData, resolveRoutePermission } from '../src/layouts/menu';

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
    expect(resolveRoutePermission('/app/access-request')).toBe('app:view');
    expect(resolveRoutePermission('/audit')).toBe('audit:view');
    expect(resolveRoutePermission('/authn/mfa')).toBe('authn:view');
    expect(resolveRoutePermission('/monitor/session')).toBe('session:view');
    expect(resolveRoutePermission('/security/setting')).toBe('security:setting:view');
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

  it('hides menu entries and empty groups without permission', () => {
    const translate = (key: string) => key;
    const menu = buildMenuData(
      translate,
      (code) => code === 'app:view' || code === 'account:user:view'
    );
    const paths = collectPaths(menu);

    expect(paths).toContain('/app/list');
    expect(paths).toContain('/app/access-request');
    expect(paths).toContain('/account/user');
    expect(paths).not.toContain('/account/user-group');
    expect(paths).not.toContain('/account/identity-source');
    expect(paths).not.toContain('/dashboard');
    expect(paths).not.toContain('/audit');
    expect(paths).not.toContain('/security');
    expect(paths).not.toContain('/setting');
    expect(menu.some((item) => item.path === '/account')).toBe(true);
  });
});
