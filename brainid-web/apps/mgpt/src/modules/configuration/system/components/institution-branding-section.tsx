import { Building2Icon } from 'lucide-react';

import { Field, FieldDescription, FieldGroup, FieldLabel, Input } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { InstitutionForm, InstitutionFormChange } from '../model';

interface InstitutionBrandingSectionProps {
  form: InstitutionForm;
  onChange: InstitutionFormChange;
}

export function InstitutionBrandingSection({ form, onChange }: InstitutionBrandingSectionProps) {
  const { t } = useI18n();
  const logo = form.logo.trim();

  return (
    <section className="p-5">
      <h2 className="mb-4 font-heading text-base font-semibold">
        {t('institutionSettings.sections.branding')}
      </h2>
      <FieldGroup className="grid gap-4 sm:grid-cols-2">
        <Field className="sm:col-span-2">
          <FieldLabel htmlFor="institution-logo">{t('institutionSettings.fields.logo')}</FieldLabel>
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
              onChange={(event) => onChange('logo', event.target.value)}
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
            onChange={(event) => onChange('domain', event.target.value)}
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
            onChange={(event) => onChange('consoleDomain', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="institution-front-title">
            {t('institutionSettings.fields.frontTitle')}
          </FieldLabel>
          <Input
            id="institution-front-title"
            value={form.frontTitle}
            onChange={(event) => onChange('frontTitle', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="institution-console-title">
            {t('institutionSettings.fields.consoleTitle')}
          </FieldLabel>
          <Input
            id="institution-console-title"
            value={form.consoleTitle}
            onChange={(event) => onChange('consoleTitle', event.target.value)}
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
            onChange={(event) => onChange('defaultUri', event.target.value)}
          />
        </Field>
      </FieldGroup>
    </section>
  );
}
