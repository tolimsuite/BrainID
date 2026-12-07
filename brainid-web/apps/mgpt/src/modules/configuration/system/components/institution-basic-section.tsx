import { Field, FieldGroup, FieldLabel, Input, Textarea } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { InstitutionForm, InstitutionFormChange } from '../model';

interface InstitutionBasicSectionProps {
  form: InstitutionForm;
  onChange: InstitutionFormChange;
}

export function InstitutionBasicSection({ form, onChange }: InstitutionBasicSectionProps) {
  const { t } = useI18n();

  return (
    <section className="border-b p-5">
      <h2 className="mb-4 font-heading text-base font-semibold">
        {t('institutionSettings.sections.basic')}
      </h2>
      <FieldGroup className="grid gap-4 sm:grid-cols-2">
        <Field>
          <FieldLabel htmlFor="institution-name">{t('institutionSettings.fields.name')}</FieldLabel>
          <Input
            id="institution-name"
            value={form.name}
            onChange={(event) => onChange('name', event.target.value)}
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
            onChange={(event) => onChange('fullName', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="institution-division">
            {t('institutionSettings.fields.division')}
          </FieldLabel>
          <Input
            id="institution-division"
            value={form.division}
            onChange={(event) => onChange('division', event.target.value)}
          />
        </Field>
        <Field className="sm:col-span-2">
          <FieldLabel htmlFor="institution-description">
            {t('institutionSettings.fields.description')}
          </FieldLabel>
          <Textarea
            id="institution-description"
            value={form.description}
            onChange={(event) => onChange('description', event.target.value)}
          />
        </Field>
      </FieldGroup>
    </section>
  );
}
