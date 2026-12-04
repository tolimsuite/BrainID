import { useEffect, useMemo, useState, type FormEvent } from 'react';

import { NetworkIcon, PlugZapIcon, RefreshCwIcon, SaveIcon, ShieldCheckIcon } from 'lucide-react';

import type { LdapContext } from '@brainid/api-client';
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
import { fetchLdapContext, testLdapContext, updateLdapContext } from '../../services/ldap-context';
import { describeError } from '../../utils/errors';

const STATUS_ACTIVE = '1';
const STATUS_DISABLED = '0';

const PRODUCT_OPTIONS = [
  { value: 'StandardLDAP', labelKey: 'ldap.products.standardLdap' },
  { value: 'OpenLDAP', labelKey: 'ldap.products.openLdap' },
  { value: 'ActiveDirectory', labelKey: 'ldap.products.activeDirectory' }
] as const;

type FormState = {
  product: string;
  status: string;
  providerUrl: string;
  principal: string;
  credentials: string;
  basedn: string;
  filters: string;
  msadDomain: string;
  accountMapping: string;
  sslSwitch: boolean;
  trustStore: string;
  trustStorePassword: string;
  description: string;
};

function emptyForm(): FormState {
  return {
    product: 'StandardLDAP',
    status: STATUS_ACTIVE,
    providerUrl: '',
    principal: '',
    credentials: '',
    basedn: '',
    filters: '',
    msadDomain: '',
    accountMapping: 'YES',
    sslSwitch: false,
    trustStore: '',
    trustStorePassword: '',
    description: ''
  };
}

function toForm(context: LdapContext): FormState {
  return {
    product: context.product || 'StandardLDAP',
    status: String(context.status === 0 ? STATUS_DISABLED : STATUS_ACTIVE),
    providerUrl: context.providerUrl ?? '',
    principal: context.principal ?? '',
    credentials: context.credentials ?? '',
    basedn: context.basedn ?? '',
    filters: context.filters ?? '',
    msadDomain: context.msadDomain ?? '',
    accountMapping: context.accountMapping === 'NO' ? 'NO' : 'YES',
    sslSwitch: context.sslSwitch === 'YES' || context.sslSwitch === 'true',
    trustStore: context.trustStore ?? '',
    trustStorePassword: context.trustStorePassword ?? '',
    description: context.description ?? ''
  };
}

export function LdapPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [saving, setSaving] = useState(false);
  const [testing, setTesting] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchLdapContext()
      .then((context) => {
        if (!active || !context) {
          return;
        }
        setForm(toForm(context));
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setFailed(true);
        toast.error(describeError(error, i18n.t('ldap.loadFailed')), {
          id: 'ldap-load',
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

  const productItems = useMemo(
    () => PRODUCT_OPTIONS.map((item) => ({ value: item.value, label: t(item.labelKey) })),
    [t]
  );

  const statusItems = useMemo(
    () => [
      { value: STATUS_ACTIVE, label: t('ldap.status.active') },
      { value: STATUS_DISABLED, label: t('ldap.status.disabled') }
    ],
    [t]
  );

  const mappingItems = useMemo(
    () => [
      { value: 'YES', label: t('ldap.booleans.yes') },
      { value: 'NO', label: t('ldap.booleans.no') }
    ],
    [t]
  );

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function buildRequest(): LdapContext {
    const providerUrl = form.providerUrl.trim();
    if (!providerUrl) {
      throw new Error(t('ldap.form.providerUrlRequired'));
    }
    const principal = form.principal.trim();
    if (!principal) {
      throw new Error(t('ldap.form.principalRequired'));
    }
    const credentials = form.credentials.trim();
    if (!credentials) {
      throw new Error(t('ldap.form.credentialsRequired'));
    }
    const basedn = form.basedn.trim();
    if (form.product !== 'ActiveDirectory' && !basedn) {
      throw new Error(t('ldap.form.basednRequired'));
    }
    const msadDomain = form.msadDomain.trim();
    if (form.product === 'ActiveDirectory' && !msadDomain) {
      throw new Error(t('ldap.form.msadDomainRequired'));
    }

    return {
      product: form.product,
      status: Number(form.status),
      providerUrl,
      principal,
      credentials,
      basedn: basedn || undefined,
      filters: form.filters.trim() || undefined,
      msadDomain: msadDomain || undefined,
      accountMapping: form.accountMapping,
      sslSwitch: form.sslSwitch ? 'YES' : 'NO',
      trustStore: form.trustStore.trim() || undefined,
      trustStorePassword: form.trustStorePassword.trim() || undefined,
      description: form.description.trim() || undefined
    };
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving || testing) {
      return;
    }

    let request: LdapContext;
    try {
      request = buildRequest();
    } catch (error) {
      toast.error(describeError(error, t('ldap.saveFailed')), { id: 'ldap-save' });
      return;
    }

    setSaving(true);
    try {
      await updateLdapContext(request);
      toast.success(t('ldap.saved'), { id: 'ldap-save' });
      setReloadNonce((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('ldap.saveFailed')), { id: 'ldap-save' });
    } finally {
      setSaving(false);
    }
  }

  async function handleTest() {
    if (saving || testing) {
      return;
    }
    setTesting(true);
    try {
      await testLdapContext();
      toast.success(t('ldap.testSuccess'), { id: 'ldap-test' });
    } catch (error) {
      toast.error(t('ldap.testFailed'), {
        id: 'ldap-test',
        description: describeError(error, t('ldap.testFailed'))
      });
    } finally {
      setTesting(false);
    }
  }

  return (
    <div ref={scope}>
      <form onSubmit={handleSubmit} className="space-y-6">
        <header className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <h1 className="font-heading text-2xl font-semibold">{t('ldap.title')}</h1>
            <Badge variant="outline" className="font-normal">
              {t('ldap.systemBadge')}
            </Badge>
          </div>
          <div className="flex items-center gap-2">
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={loading || saving || testing}
              onClick={() => setReloadNonce((value) => value + 1)}
            >
              <RefreshCwIcon className="size-3.5" />
              {t('ldap.refresh')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={loading || saving || testing || failed}
              onClick={() => void handleTest()}
            >
              <PlugZapIcon className="size-3.5" />
              {testing ? t('ldap.testing') : t('ldap.test')}
            </Button>
            <Button type="submit" size="sm" disabled={loading || saving || testing || failed}>
              <SaveIcon className="size-3.5" />
              {saving ? t('ldap.saving') : t('ldap.save')}
            </Button>
          </div>
        </header>

        {loading ? (
          <Card className="space-y-4 p-6">
            <Skeleton className="h-5 w-40" />
            <div className="grid gap-4 sm:grid-cols-2">
              {Array.from({ length: 6 }).map((_, index) => (
                <div key={`ldap-skeleton-${index}`} className="space-y-2">
                  <Skeleton className="h-4 w-24" />
                  <Skeleton className="h-8 w-full" />
                </div>
              ))}
            </div>
          </Card>
        ) : failed ? (
          <Card className="items-center gap-3 p-10 text-center">
            <p className="text-sm text-muted-foreground">{t('ldap.loadFailed')}</p>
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
                  <NetworkIcon className="size-4" />
                </span>
                <div>
                  <h2 className="font-heading text-base font-semibold">{t('ldap.sectionBasic')}</h2>
                  <p className="text-xs text-muted-foreground">
                    {t('ldap.sectionBasicDescription')}
                  </p>
                </div>
              </div>
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field>
                  <FieldLabel>{t('ldap.form.product')}</FieldLabel>
                  <Select
                    value={form.product}
                    onValueChange={(value) => {
                      if (value) {
                        setField('product', String(value));
                      }
                    }}
                    items={productItems}
                  >
                    <SelectTrigger className="w-full">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      {productItems.map((item) => (
                        <SelectItem key={item.value} value={item.value}>
                          {item.label}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                  <FieldDescription>{t('ldap.form.productHint')}</FieldDescription>
                </Field>
                <Field>
                  <FieldLabel>{t('ldap.form.status')}</FieldLabel>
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
                  <FieldDescription>{t('ldap.form.statusHint')}</FieldDescription>
                </Field>
                <Field className="sm:col-span-2">
                  <FieldLabel htmlFor="ldap-provider-url">{t('ldap.form.providerUrl')}</FieldLabel>
                  <Input
                    id="ldap-provider-url"
                    value={form.providerUrl}
                    placeholder={t('ldap.form.providerUrlPlaceholder')}
                    className="font-mono"
                    onChange={(event) => setField('providerUrl', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="ldap-principal">{t('ldap.form.principal')}</FieldLabel>
                  <Input
                    id="ldap-principal"
                    value={form.principal}
                    autoComplete="off"
                    onChange={(event) => setField('principal', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="ldap-credentials">{t('ldap.form.credentials')}</FieldLabel>
                  <Input
                    id="ldap-credentials"
                    type="password"
                    value={form.credentials}
                    autoComplete="new-password"
                    onChange={(event) => setField('credentials', event.target.value)}
                  />
                  <FieldDescription>{t('ldap.form.credentialsHint')}</FieldDescription>
                </Field>
                <Field>
                  <FieldLabel htmlFor="ldap-basedn">{t('ldap.form.basedn')}</FieldLabel>
                  <Input
                    id="ldap-basedn"
                    value={form.basedn}
                    placeholder={t('ldap.form.basednPlaceholder')}
                    className="font-mono"
                    onChange={(event) => setField('basedn', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="ldap-filters">{t('ldap.form.filters')}</FieldLabel>
                  <Input
                    id="ldap-filters"
                    value={form.filters}
                    placeholder={t('ldap.form.filtersPlaceholder')}
                    className="font-mono"
                    onChange={(event) => setField('filters', event.target.value)}
                  />
                  <FieldDescription>{t('ldap.form.filtersHint')}</FieldDescription>
                </Field>
                <Field>
                  <FieldLabel htmlFor="ldap-msad-domain">{t('ldap.form.msadDomain')}</FieldLabel>
                  <Input
                    id="ldap-msad-domain"
                    value={form.msadDomain}
                    placeholder={t('ldap.form.msadDomainPlaceholder')}
                    onChange={(event) => setField('msadDomain', event.target.value)}
                  />
                  <FieldDescription>{t('ldap.form.msadDomainHint')}</FieldDescription>
                </Field>
              </FieldGroup>
            </section>

            <section className="border-b p-5">
              <div className="mb-4 flex items-center gap-2">
                <span className="grid size-9 place-items-center rounded-lg bg-brand-soft text-brand">
                  <ShieldCheckIcon className="size-4" />
                </span>
                <div>
                  <h2 className="font-heading text-base font-semibold">
                    {t('ldap.sectionMapping')}
                  </h2>
                  <p className="text-xs text-muted-foreground">
                    {t('ldap.sectionMappingDescription')}
                  </p>
                </div>
              </div>
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field>
                  <FieldLabel>{t('ldap.form.accountMapping')}</FieldLabel>
                  <Select
                    value={form.accountMapping}
                    onValueChange={(value) => {
                      if (value) {
                        setField('accountMapping', String(value));
                      }
                    }}
                    items={mappingItems}
                  >
                    <SelectTrigger className="w-full">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      {mappingItems.map((item) => (
                        <SelectItem key={item.value} value={item.value}>
                          {item.label}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                  <FieldDescription>{t('ldap.form.accountMappingHint')}</FieldDescription>
                </Field>
                <Field>
                  <div className="flex h-9 items-center gap-2">
                    <Checkbox
                      id="ldap-ssl-switch"
                      checked={form.sslSwitch}
                      onCheckedChange={(value) => setField('sslSwitch', value === true)}
                    />
                    <label htmlFor="ldap-ssl-switch" className="cursor-pointer text-sm">
                      {t('ldap.form.sslSwitch')}
                    </label>
                  </div>
                  <FieldDescription>{t('ldap.form.sslHint')}</FieldDescription>
                </Field>
                <Field>
                  <FieldLabel htmlFor="ldap-trust-store">{t('ldap.form.trustStore')}</FieldLabel>
                  <Input
                    id="ldap-trust-store"
                    value={form.trustStore}
                    placeholder="/etc/brainid/truststore.jks"
                    className="font-mono"
                    onChange={(event) => setField('trustStore', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="ldap-trust-store-password">
                    {t('ldap.form.trustStorePassword')}
                  </FieldLabel>
                  <Input
                    id="ldap-trust-store-password"
                    type="password"
                    value={form.trustStorePassword}
                    autoComplete="new-password"
                    onChange={(event) => setField('trustStorePassword', event.target.value)}
                  />
                </Field>
                <Field className="sm:col-span-2">
                  <FieldLabel htmlFor="ldap-description">{t('ldap.form.note')}</FieldLabel>
                  <Textarea
                    id="ldap-description"
                    value={form.description}
                    onChange={(event) => setField('description', event.target.value)}
                  />
                </Field>
              </FieldGroup>
            </section>

            <p className="bg-muted/20 px-5 py-3 text-xs text-muted-foreground">
              {t('ldap.testHint')}
            </p>
          </Card>
        )}
      </form>
    </div>
  );
}
