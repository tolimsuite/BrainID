import { createRoute, lazyRouteComponent } from '@tanstack/react-router';

import { consoleRoute } from '../console';

export const organizationsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/users/organizations',
  component: lazyRouteComponent(
    () => import('../../modules/users/organizations'),
    'OrganizationPage'
  )
});

export const organizationCreateRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/users/organizations/new',
  component: lazyRouteComponent(
    () => import('../../modules/users/organizations'),
    'OrganizationCreatePage'
  )
});

export const organizationEditRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/users/organizations/$orgId',
  component: lazyRouteComponent(
    () => import('../../modules/users/organizations'),
    'OrganizationEditPage'
  )
});

export const usersRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/users/list',
  component: lazyRouteComponent(() => import('../../modules/users/list'), 'IdentityPage')
});

export const userCreateRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/users/list/new',
  component: lazyRouteComponent(() => import('../../modules/users/list'), 'UserCreatePage')
});

export const userEditRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/users/list/$userId',
  component: lazyRouteComponent(() => import('../../modules/users/list'), 'UserEditPage')
});

export const groupsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/users/groups',
  component: lazyRouteComponent(() => import('../../modules/users/groups'), 'GroupPage')
});

export const groupMembersRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/users/group-members',
  component: lazyRouteComponent(
    () => import('../../modules/users/group-members'),
    'GroupMemberPage'
  )
});

export const tagsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/users/tags',
  component: lazyRouteComponent(() => import('../../modules/users/tags'), 'UserTagPage')
});

export const userLifecycleRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/users/lifecycle',
  component: lazyRouteComponent(() => import('../../modules/users/lifecycle'), 'IdentityToolsPage')
});

export const invitationsRoute = createRoute({
  getParentRoute: () => consoleRoute,
  path: '/users/invitations',
  component: lazyRouteComponent(() => import('../../modules/users/invitations'), 'InvitationPage')
});
