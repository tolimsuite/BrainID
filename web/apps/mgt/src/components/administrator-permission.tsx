import { apiClient } from '@brainid/api-client';
import type { AdminRoleBrief } from '@brainid/api-client';
import { useAuth } from '@brainid/site-authentication/react';
import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { ReactElement, ReactNode } from 'react';

export type AdministratorPermissionStatus = 'idle' | 'loading' | 'ready' | 'error';

export interface AdministratorPermissionContextValue {
  roles: AdminRoleBrief[];
  permissions: string[];
  status: AdministratorPermissionStatus;
  loading: boolean;
  hasPermission: (code: string) => boolean;
}

const defaultContextValue: AdministratorPermissionContextValue = {
  roles: [],
  permissions: [],
  status: 'error',
  loading: false,
  hasPermission: () => false
};

const AdministratorPermissionContext = createContext<AdministratorPermissionContextValue>(
  defaultContextValue
);

interface PermissionState {
  status: AdministratorPermissionStatus;
  roles: AdminRoleBrief[];
  permissions: string[];
}

const INITIAL_STATE: PermissionState = {
  status: 'idle',
  roles: [],
  permissions: []
};

export const ADMIN_PERMISSION_REFRESH_INTERVAL_MS = 15_000;

function sameRoleList(left: AdminRoleBrief[], right: AdminRoleBrief[]): boolean {
  return (
    left.length === right.length &&
    left.every(
      (role, index) =>
        role.id === right[index]?.id &&
        role.name === right[index]?.name &&
        role.code === right[index]?.code
    )
  );
}

function sameStringList(left: string[], right: string[]): boolean {
  return left.length === right.length && left.every((value, index) => value === right[index]);
}

export const AdministratorPermissionProvider = ({
  children
}: Readonly<{ children: ReactNode }>): ReactElement => {
  const { currentUser, loading: authLoading } = useAuth();
  const [state, setState] = useState<PermissionState>(INITIAL_STATE);

  useEffect(() => {
    if (authLoading || !currentUser) {
      setState(INITIAL_STATE);
      return undefined;
    }
    let active = true;
    let inFlight = false;
    let initialized = false;

    const loadPermissions = (initial: boolean): void => {
      if (!active || inFlight) {
        return;
      }
      inFlight = true;
      if (initial) {
        setState({ status: 'loading', roles: [], permissions: [] });
      }
      void apiClient.systemAdministrator
        .mgtAdministratorGetCurrentPermissions()
        .then(({ data }) => {
          if (!active) {
            return;
          }
          if (data.success && data.result) {
            const roles = data.result.roles ?? [];
            const permissions = data.result.permissions ?? [];
            initialized = true;
            setState((previous) => {
              if (
                previous.status === 'ready' &&
                sameRoleList(previous.roles, roles) &&
                sameStringList(previous.permissions, permissions)
              ) {
                return previous;
              }
              return { status: 'ready', roles, permissions };
            });
            return;
          }
          if (initial || !initialized) {
            setState({ status: 'error', roles: [], permissions: [] });
          }
        })
        .catch(() => {
          if (active && (initial || !initialized)) {
            setState({ status: 'error', roles: [], permissions: [] });
          }
        })
        .finally(() => {
          inFlight = false;
        });
    };

    const refreshVisiblePermissions = (): void => {
      if (document.visibilityState !== 'hidden') {
        loadPermissions(false);
      }
    };

    loadPermissions(true);
    const interval = window.setInterval(
      refreshVisiblePermissions,
      ADMIN_PERMISSION_REFRESH_INTERVAL_MS
    );
    window.addEventListener('focus', refreshVisiblePermissions);
    document.addEventListener('visibilitychange', refreshVisiblePermissions);
    return () => {
      active = false;
      window.clearInterval(interval);
      window.removeEventListener('focus', refreshVisiblePermissions);
      document.removeEventListener('visibilitychange', refreshVisiblePermissions);
    };
  }, [authLoading, currentUser]);

  const hasPermission = useCallback(
    (code: string): boolean =>
      state.status === 'ready' &&
      (state.permissions.includes('*') || state.permissions.includes(code)),
    [state.permissions, state.status]
  );

  const value = useMemo<AdministratorPermissionContextValue>(
    () => ({
      roles: state.roles,
      permissions: state.permissions,
      status: state.status,
      loading: state.status === 'loading' || state.status === 'idle',
      hasPermission
    }),
    [hasPermission, state.permissions, state.roles, state.status]
  );

  return (
    <AdministratorPermissionContext.Provider value={value}>
      {children}
    </AdministratorPermissionContext.Provider>
  );
};

export function useAdministratorPermission(): AdministratorPermissionContextValue {
  return useContext(AdministratorPermissionContext);
}
