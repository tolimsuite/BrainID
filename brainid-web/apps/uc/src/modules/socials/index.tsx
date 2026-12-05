import { useEffect, useState } from 'react';

import { LinkIcon, UnlinkIcon } from 'lucide-react';

import {
  Badge,
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
  Skeleton,
  toast
} from '@brainid/share-ui';

import { ConfirmDialog } from '../../components/confirm-dialog';
import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { describeError } from '../../utils/errors';
import { ucApi, type Socials } from '../../utils/uc-api';

export function SocialsPage() {
  const { t } = useI18n();
  const [socials, setSocials] = useState<Socials | null>(null);
  const [busy, setBusy] = useState(false);
  const [unbinding, setUnbinding] = useState<string | null>(null);

  async function load() {
    try {
      setSocials(await ucApi.socials());
    } catch (error) {
      toast.error(describeError(error, t('socials.failed')), { id: 'socials-load' });
    }
  }

  useEffect(() => {
    if (new URLSearchParams(window.location.search).get('social') === 'bound') {
      toast.success(t('socials.bound'), { id: 'socials-bound' });
      window.history.replaceState(null, '', window.location.pathname);
    }
    void load();
  }, []);

  async function bind(provider: string) {
    setBusy(true);
    try {
      const result = await ucApi.socialAuthorize(provider);
      if (!result.authorizeUrl) {
        throw new Error('The provider did not return an authorization URL');
      }
      window.location.assign(result.authorizeUrl);
    } catch (error) {
      toast.error(describeError(error, t('socials.failed')), { id: 'socials-bind' });
      setBusy(false);
    }
  }

  async function unbind(id: string) {
    setUnbinding(null);
    setBusy(true);
    try {
      await ucApi.socialDelete(id);
      toast.success(t('socials.unbound'), { id: 'socials-unbind' });
      await load();
    } catch (error) {
      toast.error(describeError(error, t('socials.failed')), { id: 'socials-unbind' });
    } finally {
      setBusy(false);
    }
  }

  return (
    <UcShell>
      <Card>
        <CardHeader>
          <CardTitle>{t('socials.title')}</CardTitle>
          <CardDescription>{t('socials.description')}</CardDescription>
        </CardHeader>
        <CardContent className="space-y-6">
          {!socials ? (
            <Skeleton className="h-16 w-full" />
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
                        onClick={() => void bind(provider)}
                      >
                        <LinkIcon className="size-4" />
                        {t('socials.bind')} {provider}
                      </Button>
                    ))
                  )}
                </div>
              </section>
              <section className="space-y-2">
                <h2 className="text-sm font-medium">{t('socials.bindings')}</h2>
                {socials.bindings.length === 0 ? (
                  <p className="text-sm text-muted-foreground">{t('socials.empty')}</p>
                ) : (
                  <ul className="divide-y divide-border rounded-lg border border-border">
                    {socials.bindings.map((binding) => (
                      <li
                        key={binding.id}
                        className="flex items-center justify-between gap-3 px-4 py-3"
                      >
                        <div className="flex items-center gap-3">
                          <Badge variant="secondary">{binding.provider}</Badge>
                          <span className="text-xs text-muted-foreground">
                            {binding.socialUserId ?? '—'}
                          </span>
                        </div>
                        <Button
                          type="button"
                          variant="ghost"
                          size="sm"
                          disabled={busy}
                          onClick={() => binding.id && setUnbinding(binding.id)}
                        >
                          <UnlinkIcon className="size-4" />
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

      <ConfirmDialog
        open={unbinding !== null}
        title={t('socials.unbind')}
        confirmLabel={t('socials.unbind')}
        cancelLabel={t('common.cancel')}
        destructive
        onConfirm={() => unbinding && void unbind(unbinding)}
        onOpenChange={(open) => !open && setUnbinding(null)}
      />
    </UcShell>
  );
}