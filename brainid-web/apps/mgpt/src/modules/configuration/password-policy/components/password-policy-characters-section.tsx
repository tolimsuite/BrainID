import { ShieldCheckIcon } from 'lucide-react';

import { Field, FieldDescription, FieldGroup, FieldLabel, Input } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { PasswordPolicyForm, PasswordPolicyFormChange } from '../model';
import { PasswordPolicySectionHeader } from './password-policy-section-header';

interface PasswordPolicyCharactersSectionProps {
  form: PasswordPolicyForm;
  onChange: PasswordPolicyFormChange;
}

export function PasswordPolicyCharactersSection({
  form,
  onChange
}: PasswordPolicyCharactersSectionProps) {
  const { t } = useI18n();

  return (
    <section className="border-b p-5">
      <PasswordPolicySectionHeader
        icon={ShieldCheckIcon}
        title={t('passwordPolicy.sectionCharacters')}
        description={t('passwordPolicy.sectionCharactersDescription')}
      />
      <FieldGroup className="grid gap-4 sm:grid-cols-2">
        <Field>
          <FieldLabel htmlFor="policy-lower-case">{t('passwordPolicy.form.lowerCase')}</FieldLabel>
          <Input
            id="policy-lower-case"
            type="number"
            min={0}
            value={form.lowerCase}
            onChange={(event) => onChange('lowerCase', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="policy-upper-case">{t('passwordPolicy.form.upperCase')}</FieldLabel>
          <Input
            id="policy-upper-case"
            type="number"
            min={0}
            value={form.upperCase}
            onChange={(event) => onChange('upperCase', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="policy-digits">{t('passwordPolicy.form.digits')}</FieldLabel>
          <Input
            id="policy-digits"
            type="number"
            min={0}
            value={form.digits}
            onChange={(event) => onChange('digits', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="policy-special-char">
            {t('passwordPolicy.form.specialChar')}
          </FieldLabel>
          <Input
            id="policy-special-char"
            type="number"
            min={0}
            value={form.specialChar}
            onChange={(event) => onChange('specialChar', event.target.value)}
          />
          <FieldDescription>{t('passwordPolicy.form.charCountHint')}</FieldDescription>
        </Field>
      </FieldGroup>
    </section>
  );
}
