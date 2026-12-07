import { Field, FieldGroup, FieldLabel, Input, Textarea } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { InstitutionForm, InstitutionFormChange } from '../model';

interface InstitutionAddressSectionProps {
  form: InstitutionForm;
  onChange: InstitutionFormChange;
}

export function InstitutionAddressSection({ form, onChange }: InstitutionAddressSectionProps) {
  const { t } = useI18n();

  return (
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
            onChange={(event) => onChange('country', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="institution-region">
            {t('institutionSettings.fields.region')}
          </FieldLabel>
          <Input
            id="institution-region"
            value={form.region}
            onChange={(event) => onChange('region', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="institution-locality">
            {t('institutionSettings.fields.locality')}
          </FieldLabel>
          <Input
            id="institution-locality"
            value={form.locality}
            onChange={(event) => onChange('locality', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="institution-street">
            {t('institutionSettings.fields.street')}
          </FieldLabel>
          <Input
            id="institution-street"
            value={form.street}
            onChange={(event) => onChange('street', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="institution-postal-code">
            {t('institutionSettings.fields.postalCode')}
          </FieldLabel>
          <Input
            id="institution-postal-code"
            value={form.postalCode}
            onChange={(event) => onChange('postalCode', event.target.value)}
          />
        </Field>
        <Field className="sm:col-span-2">
          <FieldLabel htmlFor="institution-address">
            {t('institutionSettings.fields.address')}
          </FieldLabel>
          <Textarea
            id="institution-address"
            value={form.address}
            onChange={(event) => onChange('address', event.target.value)}
          />
        </Field>
      </FieldGroup>
    </section>
  );
}
