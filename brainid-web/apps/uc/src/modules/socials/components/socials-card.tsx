import { LinkIcon, UnlinkIcon } from 'lucide-react';

import {
  Badge,
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  Skeleton
} from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import type { Socials } from '../../../utils/uc-api';
import { providerLabel, type UnbindTarget } from '../model';

type SocialsCardProps = {
  socials: Socials | null;
  busy: boolean;
  loadFailed: boolean;
  onBind: (provider: string) => void;
  onUnbind: (target: UnbindTarget) => void;
  onRetry: () => void;
};

export function SocialsCard({
  socials,
  busy,
  loadFailed,
  onBind,
  onUnbind,
  onRetry
}: SocialsCardProps) {
  const { t } = useI18n();

  return (
    <Card>
      <CardHeader>
        <h1 className="font-heading text-2xl font-semibold">{t('socials.title')}</h1>
        <CardDescription>{t('socials.description')}</CardDescription>
      </CardHeader>
      <CardContent className="space-y-6">
        {loadFailed ? (
          <div
            role="alert"
            className="flex flex-col items-start gap-3 rounded-lg border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive sm:flex-row sm:items-center sm:justify-between"
          >
            <span>{t('socials.loadFailed')}</span>
            <Button type="button" variant="outline" size="sm" onClick={onRetry}>
              {t('common.retry')}
            </Button>
          </div>
        ) : !socials ? (
          <Skeleton
            className="h-16 w-full"
            role="status"
            aria-live="polite"
            aria-label={t('common.loading')}
          />
        ) : (
          <>
            <section className="space-y-2">
              <h2 className="text-sm font-medium">{t('socials.providers')}</h2>
              <div className="flex flex-wrap gap-2">
                {socials.providers.length === 0 ? (
                  <p className="text-sm text-muted-foreground">—</p>
                ) : (
                  socials.providers.map((provider) => (
                    <Button
                      key={provider}
                      type="button"
                      variant="outline"
                      size="sm"
                      disabled={busy}
                      onClick={() => onBind(provider)}
                    >
                      <LinkIcon className="size-4" aria-hidden />
                      {t('socials.bind')} {providerLabel(provider, t)}
                    </Button>
                  ))
                )}
              </div>
            </section>
            <section className="space-y-2">
              <h2 className="text-sm font-medium">{t('socials.bindings')}</h2>
              {socials.bindings.length === 0 ? (
                <p role="status" aria-live="polite" className="text-sm text-muted-foreground">
                  {t('socials.empty')}
                </p>
              ) : (
                <ul className="divide-y divide-border rounded-lg border border-border">
                  {socials.bindings.map((binding) => (
                    <li
                      key={binding.id}
                      className="flex flex-wrap items-center justify-between gap-3 px-4 py-3"
                    >
                      <div className="flex min-w-0 items-center gap-3">
                        <Badge variant="secondary">{providerLabel(binding.provider, t)}</Badge>
                        <span className="text-xs break-all text-muted-foreground">
                          {binding.socialUserId ?? '—'}
                        </span>
                      </div>
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        disabled={busy}
                        aria-label={`${t('socials.unbind')} ${providerLabel(binding.provider, t)}`}
                        onClick={() =>
                          binding.id &&
                          onUnbind({
                            id: binding.id,
                            provider: binding.provider ?? '',
                            account: binding.socialUserId ?? '—'
                          })
                        }
                      >
                        <UnlinkIcon className="size-4" aria-hidden />
                        {t('socials.unbind')}
                      </Button>
                    </li>
                  ))}
                </ul>
              )}
            </section>
          </>
        )}
      </CardContent>
    </Card>
  );
}
