import { useEffect, useMemo, useState, type FormEvent } from 'react';

import { MailIcon, RefreshCwIcon, SaveIcon, SendIcon } from 'lucide-react';

import type { EmailSender } from '@brainid/api-client';
import {
  Badge,
  Button,
  Card,
  Checkbox,
  Field,
  FieldDescription,
  FieldGroup,
  FieldLabel,
  Input,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
  Skeleton,
  Textarea,
  toast
} from '@brainid/share-ui';

import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { i18n, useI18n } from '../../i18n';
import { fetchEmailSender, updateEmailSender } from '../../services/email-sender';
import { describeError } from '../../utils/errors';

const PROTOCOL_OPTIONS = ['smtp', 'smtps'];
const ENCODING_OPTIONS = ['utf-8', 'GBK', 'GB2312'];

type FormState = {
  smtpHost: string;
  port: string;
  sslSwitch: boolean;
  protocol: string;
  encoding: string;
  account: string;
  credentials: string;
  sender: string;
  status: string;
  description: string;
};

function emptyForm(): FormState {
  return {
    smtpHost: '',
    port: '465',
    sslSwitch: true,
    protocol: 'smtp',
    encoding: 'utf-8',
    account: '',
    credentials: '',
    sender: '',
    status: '1',
    description: ''
  };
}

function toForm(sender: EmailSender): FormState {
  return {
    smtpHost: sender.smtpHost ?? '',
    port: String(sender.port ?? 465),
    sslSwitch: sender.sslSwitch === 1,
    protocol: sender.protocol || 'smtp',
    encoding: sender.encoding || 'utf-8',
    account: sender.account ?? '',
    credentials: sender.credentials ?? '',
    sender: sender.sender ?? '',
    status: String(sender.status === 0 ? 0 : 1),
    description: sender.description ?? ''
  };
}

export function EmailSettingsPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [saving, setSaving] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchEmailSender()
      .then((sender) => {
        if (!active || !sender) {
          return;
        }
        setForm(toForm(sender));
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setFailed(true);
        toast.error(describeError(error, i18n.t('emailSettings.loadFailed')), {
          id: 'email-settings-load',
          action: {
            label: i18n.t('common.retry'),
            onClick: () => setReloadNonce((value) => value + 1)
          }
        });
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [reloadNonce]);

  const protocolItems = useMemo(() => {
    const values = [...PROTOCOL_OPTIONS];
    if (form.protocol && !values.includes(form.protocol)) {
      values.push(form.protocol);
    }
    return values.map((value) => ({ value, label: value }));
  }, [form.protocol]);

  const encodingItems = useMemo(() => {
    const values = [...ENCODING_OPTIONS];
    if (form.encoding && !values.includes(form.encoding)) {
      values.push(form.encoding);
    }
    return values.map((value) => ({ value, label: value }));
  }, [form.encoding]);

  const statusItems = useMemo(
    () => [
      { value: '1', label: t('emailSettings.status.active') },
      { value: '0', label: t('emailSettings.status.disabled') }
    ],
    [t]
  );

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function buildRequest(): EmailSender {
    const smtpHost = form.smtpHost.trim();
    if (!smtpHost) {
      throw new Error(t('emailSettings.form.smtpHostRequired'));
    }
    const port = Number(form.port);
    if (!Number.isFinite(port) || port <= 0 || port > 65535) {
      throw new Error(t('emailSettings.form.portInvalid'));
    }
    const account = form.account.trim();
    if (!account) {
      throw new Error(t('emailSettings.form.accountRequired'));
    }
    const credentials = form.credentials.trim();
    if (!credentials) {
      throw new Error(t('emailSettings.form.credentialsRequired'));
    }
    const sender = form.sender.trim();
    if (!sender) {
      throw new Error(t('emailSettings.form.senderRequired'));
    }

    return {
      smtpHost,
      port: Math.round(port),
      sslSwitch: form.sslSwitch ? 1 : 0,
      protocol: form.protocol,
      encoding: form.encoding,
      account,
      credentials,
      sender,
      status: Number(form.status),
      description: form.description.trim() || undefined
    };
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }

    let request: EmailSender;
    try {
      request = buildRequest();
    } catch (error) {
      toast.error(describeError(error, t('emailSettings.saveFailed')), {
        id: 'email-settings-save'
      });
      return;
    }

    setSaving(true);
    try {
      await updateEmailSender(request);
      toast.success(t('emailSettings.saved'), { id: 'email-settings-save' });
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('emailSettings.saveFailed')), {
        id: 'email-settings-save'
      });
    } finally {
      setSaving(false);
    }
  }

  return (
    <div ref={scope}>
      <form onSubmit={handleSubmit} className="space-y-6">
        <header className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <h1 className="font-heading text-2xl font-semibold">{t('emailSettings.title')}</h1>
            <Badge variant="outline" className="font-normal">
              {t('emailSettings.systemBadge')}
            </Badge>
          </div>
          <div className="flex items-center gap-2">
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={loading || saving}
              onClick={() => setReloadNonce((value) => value + 1)}
            >
              <RefreshCwIcon className="size-3.5" />
              {t('emailSettings.refresh')}
            </Button>
            <Button type="submit" size="sm" disabled={loading || saving || failed}>
              <SaveIcon className="size-3.5" />
              {saving ? t('emailSettings.saving') : t('emailSettings.save')}
            </Button>
          </div>
        </header>

        {loading ? (
          <Card className="space-y-4 p-6">
            <Skeleton className="h-5 w-40" />
            <div className="grid gap-4 sm:grid-cols-2">
              {Array.from({ length: 6 }).map((_, index) => (
                <div key={`email-skeleton-${index}`} className="space-y-2">
                  <Skeleton className="h-4 w-24" />
                  <Skeleton className="h-8 w-full" />
                </div>
              ))}
            </div>
          </Card>
        ) : failed ? (
          <Card className="items-center gap-3 p-10 text-center">
            <p className="text-sm text-muted-foreground">{t('emailSettings.loadFailed')}</p>
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => setReloadNonce((value) => value + 1)}
            >
              {t('common.retry')}
            </Button>
          </Card>
        ) : (
          <Card className="gap-0 overflow-hidden p-0">
            <section className="border-b p-5">
              <div className="mb-4 flex items-center gap-2">
                <span className="grid size-9 place-items-center rounded-lg bg-brand-soft text-brand">
                  <SendIcon className="size-4" />
                </span>
                <div>
                  <h2 className="font-heading text-base font-semibold">
                    {t('emailSettings.sectionServer')}
                  </h2>
                  <p className="text-xs text-muted-foreground">
                    {t('emailSettings.sectionServerDescription')}
                  </p>
                </div>
              </div>
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field className="sm:col-span-2">
                  <FieldLabel htmlFor="email-smtp-host">
                    {t('emailSettings.form.smtpHost')}
                  </FieldLabel>
                  <Input
                    id="email-smtp-host"
                    value={form.smtpHost}
                    placeholder="smtp.example.com"
                    className="font-mono"
                    onChange={(event) => setField('smtpHost', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="email-port">{t('emailSettings.form.port')}</FieldLabel>
                  <Input
                    id="email-port"
                    type="number"
                    min={1}
                    max={65535}
                    value={form.port}
                    onChange={(event) => setField('port', event.target.value)}
                  />
                  <FieldDescription>{t('emailSettings.form.portHint')}</FieldDescription>
                </Field>
                <Field>
                  <FieldLabel>{t('emailSettings.form.protocol')}</FieldLabel>
                  <Select
                    value={form.protocol}
                    onValueChange={(value) => {
                      if (value) {
                        setField('protocol', String(value));
                      }
                    }}
                    items={protocolItems}
                  >
                    <SelectTrigger className="w-full">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      {protocolItems.map((item) => (
                        <SelectItem key={item.value} value={item.value}>
                          {item.label}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </Field>
                <Field>
                  <FieldLabel>{t('emailSettings.form.encoding')}</FieldLabel>
                  <Select
                    value={form.encoding}
                    onValueChange={(value) => {
                      if (value) {
                        setField('encoding', String(value));
                      }
                    }}
                    items={encodingItems}
                  >
                    <SelectTrigger className="w-full">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      {encodingItems.map((item) => (
                        <SelectItem key={item.value} value={item.value}>
                          {item.label}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </Field>
                <Field>
                  <div className="flex h-9 items-center gap-2">
                    <Checkbox
                      id="email-ssl-switch"
                      checked={form.sslSwitch}
                      onCheckedChange={(value) => setField('sslSwitch', value === true)}
                    />
                    <label htmlFor="email-ssl-switch" className="cursor-pointer text-sm">
                      {t('emailSettings.form.sslSwitch')}
                    </label>
                  </div>
                  <FieldDescription>{t('emailSettings.form.sslHint')}</FieldDescription>
                </Field>
              </FieldGroup>
            </section>

            <section className="border-b p-5">
              <div className="mb-4 flex items-center gap-2">
                <span className="grid size-9 place-items-center rounded-lg bg-brand-soft text-brand">
                  <MailIcon className="size-4" />
                </span>
                <div>
                  <h2 className="font-heading text-base font-semibold">
                    {t('emailSettings.sectionAccount')}
                  </h2>
                  <p className="text-xs text-muted-foreground">
                    {t('emailSettings.sectionAccountDescription')}
                  </p>
                </div>
              </div>
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field>
                  <FieldLabel htmlFor="email-account">{t('emailSettings.form.account')}</FieldLabel>
                  <Input
                    id="email-account"
                    value={form.account}
                    placeholder="no-reply@example.com"
                    autoComplete="off"
                    onChange={(event) => setField('account', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="email-credentials">
                    {t('emailSettings.form.credentials')}
                  </FieldLabel>
                  <Input
                    id="email-credentials"
                    type="password"
                    value={form.credentials}
                    autoComplete="new-password"
                    onChange={(event) => setField('credentials', event.target.value)}
                  />
                  <FieldDescription>{t('emailSettings.form.credentialsHint')}</FieldDescription>
                </Field>
                <Field className="sm:col-span-2">
                  <FieldLabel htmlFor="email-sender">{t('emailSettings.form.sender')}</FieldLabel>
                  <Input
                    id="email-sender"
                    value={form.sender}
                    placeholder={t('emailSettings.form.senderPlaceholder')}
                    onChange={(event) => setField('sender', event.target.value)}
                  />
                  <FieldDescription>{t('emailSettings.form.senderHint')}</FieldDescription>
                </Field>
              </FieldGroup>
            </section>

            <section className="p-5">
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field>
                  <FieldLabel>{t('emailSettings.form.status')}</FieldLabel>
                  <Select
                    value={form.status}
                    onValueChange={(value) => {
                      if (value) {
                        setField('status', String(value));
                      }
                    }}
                    items={statusItems}
                  >
                    <SelectTrigger className="w-full">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      {statusItems.map((item) => (
                        <SelectItem key={item.value} value={item.value}>
                          {item.label}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                  <FieldDescription>{t('emailSettings.form.statusHint')}</FieldDescription>
                </Field>
                <Field className="sm:col-span-2">
                  <FieldLabel htmlFor="email-description">
                    {t('emailSettings.form.note')}
                  </FieldLabel>
                  <Textarea
                    id="email-description"
                    value={form.description}
                    onChange={(event) => setField('description', event.target.value)}
                  />
                </Field>
              </FieldGroup>
            </section>
          </Card>
        )}
      </form>
    </div>
  );
}
