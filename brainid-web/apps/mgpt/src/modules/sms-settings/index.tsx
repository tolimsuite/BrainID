import { useEffect, useMemo, useState, type FormEvent } from 'react';

import { MessageSquareIcon, RefreshCwIcon, SaveIcon, SmartphoneIcon } from 'lucide-react';

import type { SmsProvider } from '@brainid/api-client';
import {
  Badge,
  Button,
  Card,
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
import { fetchSmsProvider, updateSmsProvider } from '../../services/sms-provider';
import { describeError } from '../../utils/errors';

const PROVIDER_OPTIONS: ReadonlyArray<{ value: string; labelKey: string }> = [
  { value: 'aliyun', labelKey: 'smsSettings.providers.aliyun' },
  { value: 'tencentcloud', labelKey: 'smsSettings.providers.tencentcloud' },
  { value: 'neteasesms', labelKey: 'smsSettings.providers.neteasesms' },
  { value: 'email', labelKey: 'smsSettings.providers.email' }
];

type FormState = {
  provider: string;
  providerName: string;
  appKey: string;
  appSecret: string;
  templateId: string;
  signName: string;
  smsSdkAppId: string;
  message: string;
  status: string;
  description: string;
};

function emptyForm(): FormState {
  return {
    provider: 'aliyun',
    providerName: '',
    appKey: '',
    appSecret: '',
    templateId: '',
    signName: '',
    smsSdkAppId: '',
    message: '',
    status: '1',
    description: ''
  };
}

function toForm(provider: SmsProvider): FormState {
  return {
    provider: provider.provider || 'aliyun',
    providerName: provider.providerName ?? '',
    appKey: provider.appKey ?? '',
    appSecret: provider.appSecret ?? '',
    templateId: provider.templateId ?? '',
    signName: provider.signName ?? '',
    smsSdkAppId: provider.smsSdkAppId ?? '',
    message: provider.message ?? '',
    status: String(provider.status === 0 ? 0 : 1),
    description: provider.description ?? ''
  };
}

export function SmsSettingsPage() {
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

    fetchSmsProvider()
      .then((provider) => {
        if (!active || !provider) {
          return;
        }
        setForm(toForm(provider));
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setFailed(true);
        toast.error(describeError(error, i18n.t('smsSettings.loadFailed')), {
          id: 'sms-settings-load',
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

  const providerItems = useMemo(
    () => PROVIDER_OPTIONS.map((item) => ({ value: item.value, label: t(item.labelKey) })),
    [t]
  );

  const statusItems = useMemo(
    () => [
      { value: '1', label: t('smsSettings.status.active') },
      { value: '0', label: t('smsSettings.status.disabled') }
    ],
    [t]
  );

  const isEmailProvider = form.provider === 'email';
  const needsSignName = form.provider === 'aliyun' || form.provider === 'tencentcloud';
  const needsSdkAppId = form.provider === 'tencentcloud';

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function handleProviderChange(value: string) {
    const label = providerItems.find((item) => item.value === value)?.label ?? value;
    setForm((current) => ({
      ...current,
      provider: value,
      providerName: current.providerName.trim() ? current.providerName : label
    }));
  }

  function buildRequest(): SmsProvider {
    const providerName = form.providerName.trim();
    if (!providerName) {
      throw new Error(t('smsSettings.form.providerNameRequired'));
    }

    const request: SmsProvider = {
      provider: form.provider,
      providerName,
      status: Number(form.status),
      message: form.message.trim() || undefined,
      description: form.description.trim() || undefined
    };

    if (isEmailProvider) {
      return request;
    }

    const appKey = form.appKey.trim();
    if (!appKey) {
      throw new Error(t('smsSettings.form.appKeyRequired'));
    }
    const appSecret = form.appSecret.trim();
    if (!appSecret) {
      throw new Error(t('smsSettings.form.appSecretRequired'));
    }
    const templateId = form.templateId.trim();
    if (!templateId) {
      throw new Error(t('smsSettings.form.templateIdRequired'));
    }
    if (needsSdkAppId && !form.smsSdkAppId.trim()) {
      throw new Error(t('smsSettings.form.smsSdkAppIdRequired'));
    }
    if (needsSignName && !form.signName.trim()) {
      throw new Error(t('smsSettings.form.signNameRequired'));
    }

    return {
      ...request,
      appKey,
      appSecret,
      templateId,
      signName: form.signName.trim() || undefined,
      smsSdkAppId: form.smsSdkAppId.trim() || undefined
    };
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }

    let request: SmsProvider;
    try {
      request = buildRequest();
    } catch (error) {
      toast.error(describeError(error, t('smsSettings.saveFailed')), {
        id: 'sms-settings-save'
      });
      return;
    }

    setSaving(true);
    try {
      await updateSmsProvider(request);
      toast.success(t('smsSettings.saved'), { id: 'sms-settings-save' });
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('smsSettings.saveFailed')), {
        id: 'sms-settings-save'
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
            <h1 className="font-heading text-2xl font-semibold">{t('smsSettings.title')}</h1>
            <Badge variant="outline" className="font-normal">
              {t('smsSettings.systemBadge')}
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
              {t('smsSettings.refresh')}
            </Button>
            <Button type="submit" size="sm" disabled={loading || saving || failed}>
              <SaveIcon className="size-3.5" />
              {saving ? t('smsSettings.saving') : t('smsSettings.save')}
            </Button>
          </div>
        </header>

        {loading ? (
          <Card className="space-y-4 p-6">
            <Skeleton className="h-5 w-40" />
            <div className="grid gap-4 sm:grid-cols-2">
              {Array.from({ length: 6 }).map((_, index) => (
                <div key={`sms-skeleton-${index}`} className="space-y-2">
                  <Skeleton className="h-4 w-24" />
                  <Skeleton className="h-8 w-full" />
                </div>
              ))}
            </div>
          </Card>
        ) : failed ? (
          <Card className="items-center gap-3 p-10 text-center">
            <p className="text-sm text-muted-foreground">{t('smsSettings.loadFailed')}</p>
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
                  <MessageSquareIcon className="size-4" />
                </span>
                <div>
                  <h2 className="font-heading text-base font-semibold">
                    {t('smsSettings.sectionProvider')}
                  </h2>
                  <p className="text-xs text-muted-foreground">
                    {t('smsSettings.sectionProviderDescription')}
                  </p>
                </div>
              </div>
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field>
                  <FieldLabel>{t('smsSettings.form.provider')}</FieldLabel>
                  <Select
                    value={form.provider}
                    onValueChange={(value) => {
                      if (value) {
                        handleProviderChange(String(value));
                      }
                    }}
                    items={providerItems}
                  >
                    <SelectTrigger className="w-full">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      {providerItems.map((item) => (
                        <SelectItem key={item.value} value={item.value}>
                          {item.label}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                  <FieldDescription>{t('smsSettings.form.providerHint')}</FieldDescription>
                </Field>
                <Field>
                  <FieldLabel htmlFor="sms-provider-name">
                    {t('smsSettings.form.providerName')}
                  </FieldLabel>
                  <Input
                    id="sms-provider-name"
                    value={form.providerName}
                    onChange={(event) => setField('providerName', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel>{t('smsSettings.form.status')}</FieldLabel>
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
                  <FieldDescription>{t('smsSettings.form.statusHint')}</FieldDescription>
                </Field>
              </FieldGroup>
            </section>

            <section className="border-b p-5">
              <div className="mb-4 flex items-center gap-2">
                <span className="grid size-9 place-items-center rounded-lg bg-brand-soft text-brand">
                  <SmartphoneIcon className="size-4" />
                </span>
                <div>
                  <h2 className="font-heading text-base font-semibold">
                    {t('smsSettings.sectionCredential')}
                  </h2>
                  <p className="text-xs text-muted-foreground">
                    {t('smsSettings.sectionCredentialDescription')}
                  </p>
                </div>
              </div>
              {isEmailProvider ? (
                <p className="rounded-lg bg-muted/40 p-4 text-sm text-muted-foreground">
                  {t('smsSettings.form.emailProviderHint')}
                </p>
              ) : (
                <FieldGroup className="grid gap-4 sm:grid-cols-2">
                  <Field>
                    <FieldLabel htmlFor="sms-app-key">{t('smsSettings.form.appKey')}</FieldLabel>
                    <Input
                      id="sms-app-key"
                      value={form.appKey}
                      autoComplete="off"
                      className="font-mono"
                      onChange={(event) => setField('appKey', event.target.value)}
                    />
                  </Field>
                  <Field>
                    <FieldLabel htmlFor="sms-app-secret">
                      {t('smsSettings.form.appSecret')}
                    </FieldLabel>
                    <Input
                      id="sms-app-secret"
                      type="password"
                      value={form.appSecret}
                      autoComplete="new-password"
                      onChange={(event) => setField('appSecret', event.target.value)}
                    />
                    <FieldDescription>{t('smsSettings.form.appSecretHint')}</FieldDescription>
                  </Field>
                  <Field>
                    <FieldLabel htmlFor="sms-template-id">
                      {t('smsSettings.form.templateId')}
                    </FieldLabel>
                    <Input
                      id="sms-template-id"
                      value={form.templateId}
                      className="font-mono"
                      onChange={(event) => setField('templateId', event.target.value)}
                    />
                  </Field>
                  {needsSignName ? (
                    <Field>
                      <FieldLabel htmlFor="sms-sign-name">
                        {t('smsSettings.form.signName')}
                      </FieldLabel>
                      <Input
                        id="sms-sign-name"
                        value={form.signName}
                        onChange={(event) => setField('signName', event.target.value)}
                      />
                    </Field>
                  ) : null}
                  {needsSdkAppId ? (
                    <Field>
                      <FieldLabel htmlFor="sms-sdk-app-id">
                        {t('smsSettings.form.smsSdkAppId')}
                      </FieldLabel>
                      <Input
                        id="sms-sdk-app-id"
                        value={form.smsSdkAppId}
                        className="font-mono"
                        onChange={(event) => setField('smsSdkAppId', event.target.value)}
                      />
                      <FieldDescription>{t('smsSettings.form.smsSdkAppIdHint')}</FieldDescription>
                    </Field>
                  ) : null}
                </FieldGroup>
              )}
            </section>

            <section className="p-5">
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field className="sm:col-span-2">
                  <FieldLabel htmlFor="sms-message">{t('smsSettings.form.message')}</FieldLabel>
                  <Textarea
                    id="sms-message"
                    value={form.message}
                    placeholder={t('smsSettings.form.messagePlaceholder')}
                    onChange={(event) => setField('message', event.target.value)}
                  />
                  <FieldDescription>{t('smsSettings.form.messageHint')}</FieldDescription>
                </Field>
                <Field className="sm:col-span-2">
                  <FieldLabel htmlFor="sms-description">{t('smsSettings.form.note')}</FieldLabel>
                  <Textarea
                    id="sms-description"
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
