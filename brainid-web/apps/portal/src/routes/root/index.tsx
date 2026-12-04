import { createRootRoute, Navigate, Outlet } from '@tanstack/react-router';

import { NavigationProgress } from '@brainid/share-ui';

import { useNavigationProgress } from '../../hooks/use-navigation-progress';
import { useI18n } from '../../i18n';

function RootComponent() {
  const active = useNavigationProgress();
  const { t } = useI18n();

  return (
    <>
      <NavigationProgress active={active} ariaLabel={t('common.loading')} />
      <Outlet />
    </>
  );
}

export const rootRoute = createRootRoute({
  component: RootComponent,
  notFoundComponent: () => <Navigate to="/error" search={{ code: '404' }} replace />
});
