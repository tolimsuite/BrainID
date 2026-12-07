import { createRouter, type ErrorComponentProps } from '@tanstack/react-router';

import { RouteError, RoutePending } from '@brainid/share-ui';

import { useI18n } from './i18n';
import { parseSearch, stringifySearch } from './routes/search';
import { routeTree } from './routes/tree';

function AppRouteError({ error, reset }: ErrorComponentProps) {
  const { t } = useI18n();

  return (
    <RouteError
      error={error}
      title={t('error.title')}
      message={t('error.unknown')}
      retryLabel={t('common.retry')}
      onRetry={reset}
    />
  );
}

function AppRoutePending() {
  const { t } = useI18n();

  return <RoutePending label={t('common.loading')} />;
}

export const router = createRouter({
  routeTree,
  parseSearch,
  stringifySearch,
  defaultErrorComponent: AppRouteError,
  defaultPendingComponent: AppRoutePending
});

declare module '@tanstack/react-router' {
  interface Register {
    router: typeof router;
  }
}
