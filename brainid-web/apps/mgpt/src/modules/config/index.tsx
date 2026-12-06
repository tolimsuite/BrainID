import { useEffect, useState, type FormEvent } from 'react';

import { Building2Icon, RefreshCwIcon, RotateCcwIcon, SaveIcon } from 'lucide-react';

import type { InstitutionView } from '@brainid/api-client';
import {
  Button,
  Card,
  Field,
  FieldDescription,
  FieldGroup,
  FieldLabel,
  Input,
  Skeleton,
  Textarea,
  toast
} from '@brainid/share-ui';

import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { i18n, useI18n } from '../../i18n';
import { fetchInstitution, updateInstitution } from '../../services/institutions';
import { describeError } from '../../utils/errors';

type FormState = {
  id?: string;
  name: string;
  fullName: string;
  division: string;
  description: string;
  contact: string;
  email: string;
  phone: string;
  fax: string;
  country: string;
  region: string;
  locality: string;
  street: string;
  postalCode: string;
  address: string;
  logo: string;
  domain: string;
  frontTitle: string;
  consoleDomain: string;
  consoleTitle: string;
  defaultUri: string;
};

function emptyForm(): FormState {
  return {
    name: '',
    fullName: '',
    division: '',
    description: '',
    contact: '',
    email: '',
    phone: '',
    fax: '',
    country: '',
    region: '',
    locality: '',
    street: '',
    postalCode: '',
    address: '',
    logo: '',
    domain: '',
    frontTitle: '',
    consoleDomain: '',
    consoleTitle: '',
    defaultUri: ''
  };
}

function toForm(institution: InstitutionView): FormState {
  return {
    id: institution.id,
    name: institution.name ?? '',
    fullName: institution.fullName ?? '',
    division: institution.division ?? '',
    description: institution.description ?? '',
    contact: institution.contact ?? '',
    email: institution.email ?? '',
    phone: institution.phone ?? '',
    fax: institution.fax ?? '',
    country: institution.country ?? '',
    region: institution.region ?? '',
    locality: institution.locality ?? '',
    street: institution.street ?? '',
    postalCode: institution.postalCode ?? '',
    address: institution.address ?? '',
    logo: institution.logo ?? '',
    domain: institution.domain ?? '',
    frontTitle: institution.frontTitle ?? '',
    consoleDomain: institution.consoleDomain ?? '',
    consoleTitle: institution.consoleTitle ?? '',
    defaultUri: institution.defaultUri ?? ''
  };
}

function toPayload(form: FormState): InstitutionView {
  return {
    id: form.id,
    name: form.name.trim(),
    fullName: form.fullName.trim() || undefined,
    division: form.division.trim() || undefined,
    description: form.description.trim() || undefined,
    contact: form.contact.trim() || undefined,
    email: form.email.trim() || undefined,
    phone: form.phone.trim() || undefined,
    fax: form.fax.trim() || undefined,
    country: form.country.trim() || undefined,
    region: form.region.trim() || undefined,
    locality: form.locality.trim() || undefined,
    street: form.street.trim() || undefined,
    postalCode: form.postalCode.trim() || undefined,
    address: form.address.trim() || undefined,
    logo: form.logo.trim() || undefined,
    domain: form.domain.trim() || undefined,
    frontTitle: form.frontTitle.trim() || undefined,
    consoleDomain: form.consoleDomain.trim() || undefined,
    consoleTitle: form.consoleTitle.trim() || undefined,
    defaultUri: form.defaultUri.trim() || undefined
  };
}

export function ConfigurationPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [form, setForm] = useState<FormState>(() => emptyForm());
  const [saved, setSaved] = useState<InstitutionView | null>(null);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [saving, setSaving] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchInstitution()
      .then((institution) => {
        if (!active) {
          return;
        }
        setSaved(institution);
        setForm(toForm(institution));
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setFailed(true);
        toast.error(describeError(error, i18n.t('institutionSettings.loadFailed')), {
          id: 'institution-load',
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

  function setField<K extends keyof FormState>(key: K, value: FormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function handleReset() {
    if (saved) {
      setForm(toForm(saved));
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    if (!form.name.trim()) {
      toast.error(t('institutionSettings.nameRequired'), { id: 'institution-save' });
      return;
    }

    const payload = toPayload(form);
    setSaving(true);
    try {
      await updateInstitution(payload);
      setSaved(payload);
      toast.success(t('institutionSettings.saved'), { id: 'institution-save' });
    } catch (error) {
      toast.error(describeError(error, t('institutionSettings.saveFailed')), {
        id: 'institution-save'
      });
    } finally {
      setSaving(false);
    }
  }

  const logo = form.logo.trim();

  return (
    <div ref={scope}>
      <form onSubmit={handleSubmit} className="space-y-6">
        <header className="flex flex-wrap items-center justify-between gap-3">
          <h1 className="font-heading text-2xl font-semibold">{t('institutionSettings.title')}</h1>
          <div className="flex items-center gap-2">
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={loading || saving}
              onClick={() => setReloadNonce((value) => value + 1)}
            >
              <RefreshCwIcon className="size-3.5" />
              {t('institutionSettings.refresh')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={loading || saving || !saved}
              onClick={handleReset}
            >
              <RotateCcwIcon className="size-3.5" />
              {t('institutionSettings.reset')}
            </Button>
            <Button type="submit" size="sm" disabled={loading || saving || failed}>
              <SaveIcon className="size-3.5" />
              {saving ? t('institutionSettings.saving') : t('institutionSettings.save')}
            </Button>
          </div>
        </header>

        {loading ? (
          <Card className="space-y-6 p-6">
            {Array.from({ length: 3 }).map((_, section) => (
              <div key={`section-skeleton-${section}`} className="space-y-4">
                <Skeleton className="h-5 w-40" />
                <div className="grid gap-4 sm:grid-cols-2">
                  {Array.from({ length: 4 }).map((_, field) => (
                    <div key={`field-skeleton-${section}-${field}`} className="space-y-2">
                      <Skeleton className="h-4 w-24" />
                      <Skeleton className="h-8 w-full" />
                    </div>
                  ))}
                </div>
              </div>
            ))}
          </Card>
        ) : failed ? (
          <Card className="items-center gap-3 p-10 text-center">
            <p className="text-sm text-muted-foreground">{t('institutionSettings.loadFailed')}</p>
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
              <h2 className="mb-4 font-heading text-base font-semibold">
                {t('institutionSettings.sections.basic')}
              </h2>
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field>
                  <FieldLabel htmlFor="institution-name">
                    {t('institutionSettings.fields.name')}
                  </FieldLabel>
                  <Input
                    id="institution-name"
                    value={form.name}
                    onChange={(event) => setField('name', event.target.value)}
                    required
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="institution-full-name">
                    {t('institutionSettings.fields.fullName')}
                  </FieldLabel>
                  <Input
                    id="institution-full-name"
                    value={form.fullName}
                    onChange={(event) => setField('fullName', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="institution-division">
                    {t('institutionSettings.fields.division')}
                  </FieldLabel>
                  <Input
                    id="institution-division"
                    value={form.division}
                    onChange={(event) => setField('division', event.target.value)}
                  />
                </Field>
                <Field className="sm:col-span-2">
                  <FieldLabel htmlFor="institution-description">
                    {t('institutionSettings.fields.description')}
                  </FieldLabel>
                  <Textarea
                    id="institution-description"
                    value={form.description}
                    onChange={(event) => setField('description', event.target.value)}
                  />
                </Field>
              </FieldGroup>
            </section>

            <section className="border-b p-5">
              <h2 className="mb-4 font-heading text-base font-semibold">
                {t('institutionSettings.sections.contact')}
              </h2>
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field>
                  <FieldLabel htmlFor="institution-contact">
                    {t('institutionSettings.fields.contact')}
                  </FieldLabel>
                  <Input
                    id="institution-contact"
                    value={form.contact}
                    onChange={(event) => setField('contact', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="institution-email">
                    {t('institutionSettings.fields.email')}
                  </FieldLabel>
                  <Input
                    id="institution-email"
                    type="email"
                    value={form.email}
                    onChange={(event) => setField('email', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="institution-phone">
                    {t('institutionSettings.fields.phone')}
                  </FieldLabel>
                  <Input
                    id="institution-phone"
                    value={form.phone}
                    onChange={(event) => setField('phone', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="institution-fax">
                    {t('institutionSettings.fields.fax')}
                  </FieldLabel>
                  <Input
                    id="institution-fax"
                    value={form.fax}
                    onChange={(event) => setField('fax', event.target.value)}
                  />
                </Field>
              </FieldGroup>
            </section>

            <section className="border-b p-5">
              <h2 className="mb-4 font-heading text-base font-semibold">
                {t('institutionSettings.sections.address')}
              </h2>
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field>
                  <FieldLabel htmlFor="institution-country">
                    {t('institutionSettings.fields.country')}
                  </FieldLabel>
                  <Input
                    id="institution-country"
                    value={form.country}
                    onChange={(event) => setField('country', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="institution-region">
                    {t('institutionSettings.fields.region')}
                  </FieldLabel>
                  <Input
                    id="institution-region"
                    value={form.region}
                    onChange={(event) => setField('region', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="institution-locality">
                    {t('institutionSettings.fields.locality')}
                  </FieldLabel>
                  <Input
                    id="institution-locality"
                    value={form.locality}
                    onChange={(event) => setField('locality', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="institution-street">
                    {t('institutionSettings.fields.street')}
                  </FieldLabel>
                  <Input
                    id="institution-street"
                    value={form.street}
                    onChange={(event) => setField('street', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="institution-postal-code">
                    {t('institutionSettings.fields.postalCode')}
                  </FieldLabel>
                  <Input
                    id="institution-postal-code"
                    value={form.postalCode}
                    onChange={(event) => setField('postalCode', event.target.value)}
                  />
                </Field>
                <Field className="sm:col-span-2">
                  <FieldLabel htmlFor="institution-address">
                    {t('institutionSettings.fields.address')}
                  </FieldLabel>
                  <Textarea
                    id="institution-address"
                    value={form.address}
                    onChange={(event) => setField('address', event.target.value)}
                  />
                </Field>
              </FieldGroup>
            </section>

            <section className="p-5">
              <h2 className="mb-4 font-heading text-base font-semibold">
                {t('institutionSettings.sections.branding')}
              </h2>
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field className="sm:col-span-2">
                  <FieldLabel htmlFor="institution-logo">
                    {t('institutionSettings.fields.logo')}
                  </FieldLabel>
                  <div className="flex items-center gap-3">
                    <span className="grid size-14 shrink-0 place-items-center overflow-hidden rounded-xl bg-brand-soft text-brand">
                      {logo ? (
                        <img src={logo} alt="" className="size-full object-contain" />
                      ) : (
                        <Building2Icon className="size-6" />
                      )}
                    </span>
                    <Input
                      id="institution-logo"
                      value={form.logo}
                      placeholder="https://example.com/logo.svg"
                      onChange={(event) => setField('logo', event.target.value)}
                    />
                  </div>
                  <FieldDescription>{t('institutionSettings.hints.logo')}</FieldDescription>
                </Field>
                <Field>
                  <FieldLabel htmlFor="institution-domain">
                    {t('institutionSettings.fields.domain')}
                  </FieldLabel>
                  <Input
                    id="institution-domain"
                    value={form.domain}
                    placeholder="oauth.example.com"
                    onChange={(event) => setField('domain', event.target.value)}
                  />
                  <FieldDescription>{t('institutionSettings.hints.domain')}</FieldDescription>
                </Field>
                <Field>
                  <FieldLabel htmlFor="institution-console-domain">
                    {t('institutionSettings.fields.consoleDomain')}
                  </FieldLabel>
                  <Input
                    id="institution-console-domain"
                    value={form.consoleDomain}
                    placeholder="console.example.com"
                    onChange={(event) => setField('consoleDomain', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="institution-front-title">
                    {t('institutionSettings.fields.frontTitle')}
                  </FieldLabel>
                  <Input
                    id="institution-front-title"
                    value={form.frontTitle}
                    onChange={(event) => setField('frontTitle', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="institution-console-title">
                    {t('institutionSettings.fields.consoleTitle')}
                  </FieldLabel>
                  <Input
                    id="institution-console-title"
                    value={form.consoleTitle}
                    onChange={(event) => setField('consoleTitle', event.target.value)}
                  />
                </Field>
                <Field className="sm:col-span-2">
                  <FieldLabel htmlFor="institution-default-uri">
                    {t('institutionSettings.fields.defaultUri')}
                  </FieldLabel>
                  <Input
                    id="institution-default-uri"
                    value={form.defaultUri}
                    placeholder="https://example.com"
                    onChange={(event) => setField('defaultUri', event.target.value)}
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
