import { Field, FieldGroup, FieldLabel, Input } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { InstitutionForm, InstitutionFormChange } from '../model';

interface InstitutionContactSectionProps {
  form: InstitutionForm;
  onChange: InstitutionFormChange;
}

export function InstitutionContactSection({ form, onChange }: InstitutionContactSectionProps) {
  const { t } = useI18n();

  return (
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
            onChange={(event) => onChange('contact', event.target.value)}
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
            onChange={(event) => onChange('email', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="institution-phone">
            {t('institutionSettings.fields.phone')}
          </FieldLabel>
          <Input
            id="institution-phone"
            value={form.phone}
            onChange={(event) => onChange('phone', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="institution-fax">{t('institutionSettings.fields.fax')}</FieldLabel>
          <Input
            id="institution-fax"
            value={form.fax}
            onChange={(event) => onChange('fax', event.target.value)}
          />
        </Field>
      </FieldGroup>
    </section>
  );
}
