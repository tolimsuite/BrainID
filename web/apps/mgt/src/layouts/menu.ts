import type { MenuDataItem } from '@ant-design/pro-components';

import type { RoutePermission } from '../../config/routes';
import routes from '../../config/routes';
import type { AppRoute } from '../../config/routes';

function findLayoutRoutes(items: AppRoute[]): AppRoute[] {
  const layout = items.find((item) => item.component?.includes('basic-layout'));
  return layout?.routes ?? [];
}

function normalizePath(pathname: string): string {
  if (pathname.length > 1 && pathname.endsWith('/')) {
    return pathname.replace(/\/+$/, '');
  }
  return pathname || '/';
}

function findRouteByPath(nodes: AppRoute[], pathname: string): AppRoute | undefined {
  for (const node of nodes) {
    if (node.path === pathname) {
      return node;
    }
    if (node.routes) {
      const nested = findRouteByPath(node.routes, pathname);
      if (nested) {
        return nested;
      }
    }
  }
  return undefined;
}

export function resolveRoutePermission(pathname: string): RoutePermission | undefined {
  return findRouteByPath(findLayoutRoutes(routes), normalizePath(pathname))?.permission;
}

export function hasRoutePermission(
  permission: RoutePermission | undefined,
  hasPermission: (code: string) => boolean
): boolean {
  if (!permission) {
    return true;
  }
  return Array.isArray(permission)
    ? permission.some((code) => hasPermission(code))
    : hasPermission(permission);
}

export function buildMenuData(
  translate: (key: string) => string,
  hasPermission: (code: string) => boolean = () => false
): MenuDataItem[] {
  const convert = (nodes: AppRoute[]): MenuDataItem[] =>
    nodes.flatMap((node) => {
      if (!node.path || node.redirect || node.hideInMenu || !node.name) {
        return [];
      }
      if (!hasRoutePermission(node.permission, hasPermission)) {
        return [];
      }
      const children = node.routes ? convert(node.routes) : undefined;
      if (node.routes && (!children || children.length === 0)) {
        return [];
      }
      return [
        {
          path: node.path,
          name: translate(node.name as string),
          icon: node.icon,
          children
        }
      ];
    });
  return convert(findLayoutRoutes(routes));
}
