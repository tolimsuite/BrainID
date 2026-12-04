import { getRouteApi, useNavigate } from '@tanstack/react-router';

import { Button } from '@brainid/share-ui';

import { AuthShell } from '../components/auth-shell';
import { useI18n } from '../i18n';

const errorRouteApi = getRouteApi('/error');

export function ErrorPage() {
  const { t } = useI18n();
  const { code = '500', message } = errorRouteApi.useSearch();
  const navigate = useNavigate();

  const descriptions: Record<string, string> = {
    '400': t('error.badRequest'),
    '401': t('error.unauthorized'),
    '403': t('error.forbidden'),
    '404': t('error.notFound'),
    '500': t('error.server'),
    '503': t('error.unavailable')
  };

  return (
    <AuthShell>
      <div className="space-y-4">
        <p className="text-sm font-medium text-muted-foreground">{code}</p>
        <h1 className="text-xl font-semibold">{t('error.title')}</h1>
        <p className="text-sm text-muted-foreground">
          {message || descriptions[code] || t('error.unknown')}
        </p>
        <Button
          type="button"
          className="w-full"
          onClick={() => navigate({ to: '/login', replace: true })}
        >
          {t('error.back')}
        </Button>
      </div>
    </AuthShell>
  );
}
