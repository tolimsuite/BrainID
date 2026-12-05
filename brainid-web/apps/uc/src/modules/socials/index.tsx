import { useEffect, useState } from 'react';

import { LinkIcon, UnlinkIcon } from 'lucide-react';

import {
  Badge,
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  Skeleton,
  toast
} from '@brainid/share-ui';

import { ConfirmDialog } from '../../components/confirm-dialog';
import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { describeError } from '../../utils/errors';
import { ucApi, type Socials } from '../../utils/uc-api';

const PROVIDER_KEYS: Record<string, string> = {
  wecom: 'socials.providerWecom',
  feishu: 'socials.providerFeishu',
  dingtalk: 'socials.providerDingtalk',
  wechatopen: 'socials.providerWechatopen'
};

type UnbindTarget = { id: string; provider: string; account: string };

export function SocialsPage() {
  const { t } = useI18n();
  const [socials, setSocials] = useState<Socials | null>(null);
  const [busy, setBusy] = useState(false);
  const [unbinding, setUnbinding] = useState<UnbindTarget | null>(null);
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadNonce, setLoadNonce] = useState(0);

  function providerLabel(provider: string | undefined): string {
    if (!provider) {
      return '—';
    }
    const key = PROVIDER_KEYS[provider];
    return key ? t(key) : provider;
  }

  async function load() {
    try {
      setLoadFailed(false);
      setSocials(await ucApi.socials());
    } catch (error) {
      setLoadFailed(true);
      toast.error(describeError(error, t('socials.loadFailed')), { id: 'socials-load' });
    }
  }

  useEffect(() => {
    const social = new URLSearchParams(window.location.search).get('social');
    if (social === 'bound') {
      toast.success(t('socials.bound'), { id: 'socials-bound' });
    }
    if (social === 'error' || social === 'failed') {
      toast.error(t('socials.bindFailed'), { id: 'socials-bound' });
    }
    if (social) {
      window.history.replaceState(null, '', window.location.pathname);
    }
    void load();
  }, [loadNonce, t]);

  async function bind(provider: string) {
    setBusy(true);
    try {
      const result = await ucApi.socialAuthorize(provider);
      if (!result.authorizeUrl) {
        throw new Error('The provider did not return an authorization URL');
      }
      window.location.assign(result.authorizeUrl);
    } catch (error) {
      toast.error(describeError(error, t('socials.bindFailed')), { id: 'socials-bind' });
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
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => setLoadNonce((value) => value + 1)}
              >
                {t('common.retry')}
              </Button>
            </div>
          ) : !socials ? (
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
                        {t('socials.bind')} {providerLabel(provider)}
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
                        className="flex flex-wrap items-center justify-between gap-3 px-4 py-3"
                      >
                        <div className="flex min-w-0 items-center gap-3">
                          <Badge variant="secondary">{providerLabel(binding.provider)}</Badge>
                          <span className="text-xs break-all text-muted-foreground">
                            {binding.socialUserId ?? '—'}
                          </span>
                        </div>
                        <Button
                          type="button"
                          variant="ghost"
                          size="sm"
                          disabled={busy}
                          onClick={() =>
                            binding.id &&
                            setUnbinding({
                              id: binding.id,
                              provider: binding.provider ?? '',
                              account: binding.socialUserId ?? '—'
                            })
                          }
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
        description={
          unbinding
            ? t('socials.unbindConfirm', {
                provider: providerLabel(unbinding.provider),
                account: unbinding.account
              })
            : undefined
        }
        confirmLabel={t('socials.unbind')}
        cancelLabel={t('common.cancel')}
        destructive
        onConfirm={() => unbinding && void unbind(unbinding.id)}
        onOpenChange={(open) => !open && setUnbinding(null)}
      />
    </UcShell>
  );
}