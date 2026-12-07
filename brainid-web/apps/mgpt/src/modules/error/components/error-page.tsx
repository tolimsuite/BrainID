import { useEffect } from 'react';

import { getRouteApi, useNavigate } from '@tanstack/react-router';

import { CircleAlertIcon } from 'lucide-react';

import { Button, toast } from '@brainid/share-ui';

import { Brand } from '../../../components/brand';
import { LocaleButton } from '../../../components/locale-button';
import { useGsapReveal } from '../../../hooks/use-gsap-reveal';
import { useI18n } from '../../../i18n';

const errorRouteApi = getRouteApi('/error');

export function ErrorPage() {
  const { t } = useI18n();
  const { code = '500', message } = errorRouteApi.useSearch();
  const navigate = useNavigate();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.985 });

  const descriptions: Record<string, string> = {
    '400': t('error.badRequest'),
    '401': t('error.unauthorized'),
    '403': t('error.forbidden'),
    '404': t('error.notFound'),
    '500': t('error.server'),
    '503': t('error.unavailable')
  };
  const description = message || descriptions[code] || t('error.unknown');

  useEffect(() => {
    toast.error(description, { id: 'page-error', duration: 8000 });
  }, [description]);

  return (
    <div className="flex min-h-svh flex-col bg-muted/40">
      <header className="flex items-center justify-between gap-4 px-6 py-5 lg:px-10">
        <Brand />
        <LocaleButton />
      </header>

      <main className="flex flex-1 items-center justify-center px-6 pb-20">
        <div ref={scope} className="flex w-full max-w-sm flex-col items-center gap-3 text-center">
          <span className="grid size-12 place-items-center rounded-full bg-destructive/10 text-destructive">
            <CircleAlertIcon className="size-6" />
          </span>
          <p className="font-mono text-xs font-medium text-muted-foreground">{code}</p>
          <div className="space-y-1">
            <h1 className="font-heading text-xl font-semibold">{t('error.title')}</h1>
            <p className="text-sm text-muted-foreground">{description}</p>
          </div>
          <Button
            type="button"
            variant="brand"
            className="mt-2 px-8"
            onClick={() => void navigate({ to: '/home/dashboard', replace: true })}
          >
            {t('error.back')}
          </Button>
        </div>
      </main>
    </div>
  );
}
