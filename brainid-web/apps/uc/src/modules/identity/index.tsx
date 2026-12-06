import { useEffect, useState, type FormEvent } from 'react';

import { RefreshCwIcon, ShieldCheckIcon } from 'lucide-react';

import {
  Badge,
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  Field,
  FieldDescription,
  FieldLabel,
  Input,
  Skeleton,
  StatusBadge,
  toast
} from '@brainid/share-ui';

import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { formatDate } from '../../utils/date';
import { describeError } from '../../utils/errors';
import { ucApi, type IdentityVerification } from '../../utils/uc-api';

export function IdentityPage() {
  const { t, locale } = useI18n();
  const [verification, setVerification] = useState<IdentityVerification | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadNonce, setLoadNonce] = useState(0);
  const [starting, setStarting] = useState(false);
  const [completing, setCompleting] = useState(false);
  const [reference, setReference] = useState('');

  function statusBadge(status: string | undefined) {
    if (status === 'verified') {
      return <StatusBadge tone="success">{t('identity.statusVerified')}</StatusBadge>;
    }
    if (status === 'failed') {
      return <StatusBadge tone="danger">{t('identity.statusFailed')}</StatusBadge>;
    }
    if (status === 'pending') {
      return <StatusBadge tone="warning">{t('identity.statusPending')}</StatusBadge>;
    }
    return <StatusBadge tone="neutral">{status ?? '—'}</StatusBadge>;
  }

  async function load() {
    setLoading(true);
    try {
      setLoadFailed(false);
      const view = await ucApi.identityStatus();
      setVerification(view);
      setReference(view.reference ?? '');
    } catch (error) {
      if ((error as { response?: { status?: number } }).response?.status === 404) {
        setVerification(null);
        setLoadFailed(false);
        return;
      }
      setLoadFailed(true);
      toast.error(describeError(error, t('identity.loadFailed')), { id: 'identity-load' });
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void load();
  }, [loadNonce, t]);

  async function start() {
    if (starting) {
      return;
    }
    setStarting(true);
    try {
      const view = await ucApi.identityStart();
      setVerification(view);
      setReference(view.reference ?? '');
      toast.success(t('identity.started'), { id: 'identity-start' });
    } catch (error) {
      toast.error(describeError(error, t('identity.startFailed')), {
        id: 'identity-start',
        duration: 8000
      });
    } finally {
      setStarting(false);
    }
  }

  async function complete(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (completing) {
      return;
    }
    const value = reference.trim();
    if (!value) {
      toast.error(t('identity.referenceRequired'), { id: 'identity-complete' });
      return;
    }
    setCompleting(true);
    try {
      const view = await ucApi.identityComplete(value);
      setVerification(view);
      toast.success(t('identity.completed'), { id: 'identity-complete' });
    } catch (error) {
      toast.error(describeError(error, t('identity.completeFailed')), {
        id: 'identity-complete',
        duration: 8000
      });
    } finally {
      setCompleting(false);
    }
  }

  return (
    <UcShell>
      <Card>
        <CardHeader>
          <h1 className="font-heading text-2xl font-semibold">{t('identity.title')}</h1>
          <CardDescription>{t('identity.description')}</CardDescription>
        </CardHeader>
        <CardContent className="space-y-6">
          {loadFailed ? (
            <div
              role="alert"
              className="flex flex-col items-start gap-3 rounded-lg border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive sm:flex-row sm:items-center sm:justify-between"
            >
              <span>{t('identity.loadFailed')}</span>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => setLoadNonce((value) => value + 1)}
              >
                {t('common.retry')}
              </Button>
            </div>
          ) : loading ? (
            <Skeleton className="h-32 w-full" />
          ) : (
            <>
              {verification ? (
                <section className="space-y-3 rounded-lg border border-border p-4">
                  <div className="flex flex-wrap items-center gap-2">
                    {statusBadge(verification.status)}
                    <Badge variant="outline">{verification.provider ?? '—'}</Badge>
                    {typeof verification.score === 'number' ? (
                      <Badge variant="secondary">
                        {t('identity.score')}: {verification.score}
                      </Badge>
                    ) : null}
                  </div>
                  <dl className="grid gap-3 text-sm sm:grid-cols-2">
                    <div className="min-w-0">
                      <dt className="text-xs text-muted-foreground">{t('identity.reference')}</dt>
                      <dd className="font-mono text-xs break-all">
                        {verification.reference ?? '—'}
                      </dd>
                    </div>
                    <div>
                      <dt className="text-xs text-muted-foreground">{t('identity.createdAt')}</dt>
                      <dd>{formatDate(verification.createdDate, locale)}</dd>
                    </div>
                    {verification.detail ? (
                      <div className="sm:col-span-2">
                        <dt className="text-xs text-muted-foreground">{t('identity.detail')}</dt>
                        <dd className="text-muted-foreground">{verification.detail}</dd>
                      </div>
                    ) : null}
                  </dl>
                </section>
              ) : (
                <p className="text-sm text-muted-foreground">{t('identity.empty')}</p>
              )}

              <div className="flex flex-wrap gap-2">
                <Button
                  type="button"
                  variant="brand"
                  disabled={starting}
                  onClick={() => void start()}
                >
                  <ShieldCheckIcon className="size-4" />
                  {starting ? t('identity.starting') : t('identity.start')}
                </Button>
                <Button
                  type="button"
                  variant="outline"
                  onClick={() => setLoadNonce((value) => value + 1)}
                >
                  <RefreshCwIcon className="size-4" />
                  {t('identity.refresh')}
                </Button>
              </div>

              <form
                onSubmit={complete}
                className="space-y-4 border-t border-border pt-6"
                aria-busy={completing}
              >
                <Field className="max-w-md">
                  <FieldLabel htmlFor="identity-reference">{t('identity.reference')}</FieldLabel>
                  <Input
                    id="identity-reference"
                    value={reference}
                    onChange={(event) => setReference(event.target.value)}
                  />
                  <FieldDescription>{t('identity.referenceHint')}</FieldDescription>
                </Field>
                <Button type="submit" variant="outline" disabled={completing}>
                  {completing ? t('identity.completing') : t('identity.complete')}
                </Button>
              </form>
            </>
          )}
        </CardContent>
      </Card>
    </UcShell>
  );
}
