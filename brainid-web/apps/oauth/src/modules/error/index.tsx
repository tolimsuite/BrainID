import { useEffect, useMemo } from 'react';

import { getRouteApi, useNavigate } from '@tanstack/react-router';

import { Button, toast } from '@brainid/share-ui';
import { CircleAlertIcon } from 'lucide-react';

import { StatusLayout } from '../../components/status-layout';
import { useI18n } from '../../i18n';

const errorRouteApi = getRouteApi('/error');

export function ErrorPage() {
  const { t } = useI18n();
  const { code = '500', message } = errorRouteApi.useSearch();
  const navigate = useNavigate();

  const description = useMemo(() => {
    const override = message?.trim();
    if (override) {
      return override;
    }
    const descriptions: Record<string, string> = {
      '400': t('error.badRequest'),
      '401': t('error.unauthorized'),
      '403': t('error.forbidden'),
      '404': t('error.notFound'),
      '500': t('error.server'),
      '503': t('error.unavailable')
    };
    return descriptions[code] ?? t('error.unknown');
  }, [code, message, t]);

  useEffect(() => {
    toast.error(description, { id: 'oauth-error' });
  }, [description]);

  return (
    <StatusLayout>
      <div className="flex flex-col items-center gap-3 text-center">
        <span className="grid size-12 place-items-center rounded-full bg-destructive/10 text-destructive">
          <CircleAlertIcon className="size-6" />
        </span>
        <p className="font-mono text-xs font-medium text-muted-foreground">{code}</p>
        <div className="space-y-1">
          <h1 className="text-xl font-semibold">{t('error.title')}</h1>
          <p className="text-sm text-muted-foreground">{description}</p>
        </div>
        <Button
          type="button"
          className="mt-2 bg-brand px-8 text-brand-foreground hover:bg-brand/90"
          onClick={() => navigate({ to: '/login', replace: true })}
        >
          {t('error.back')}
        </Button>
      </div>
    </StatusLayout>
  );
}
