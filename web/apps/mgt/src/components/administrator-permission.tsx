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
    setState({ status: 'loading', roles: [], permissions: [] });
    void apiClient.systemAdministrator
      .mgtAdministratorGetCurrentPermissions()
      .then(({ data }) => {
        if (!active) {
          return;
        }
        if (data.success && data.result) {
          setState({
            status: 'ready',
            roles: data.result.roles ?? [],
            permissions: data.result.permissions ?? []
          });
          return;
        }
        setState({ status: 'error', roles: [], permissions: [] });
      })
      .catch(() => {
        if (active) {
          setState({ status: 'error', roles: [], permissions: [] });
        }
      });
    return () => {
      active = false;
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
