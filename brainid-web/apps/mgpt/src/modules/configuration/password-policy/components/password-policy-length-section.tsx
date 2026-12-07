import { KeyRoundIcon } from 'lucide-react';

import { Field, FieldDescription, FieldGroup, FieldLabel, Input } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { PasswordPolicyForm, PasswordPolicyFormChange } from '../model';
import { PasswordPolicySectionHeader } from './password-policy-section-header';

interface PasswordPolicyLengthSectionProps {
  form: PasswordPolicyForm;
  onChange: PasswordPolicyFormChange;
}

export function PasswordPolicyLengthSection({ form, onChange }: PasswordPolicyLengthSectionProps) {
  const { t } = useI18n();

  return (
    <section className="border-b p-5">
      <PasswordPolicySectionHeader
        icon={KeyRoundIcon}
        title={t('passwordPolicy.sectionLength')}
        description={t('passwordPolicy.sectionLengthDescription')}
      />
      <FieldGroup className="grid gap-4 sm:grid-cols-2">
        <Field>
          <FieldLabel htmlFor="policy-min-length">{t('passwordPolicy.form.minLength')}</FieldLabel>
          <Input
            id="policy-min-length"
            type="number"
            min={1}
            value={form.minLength}
            onChange={(event) => onChange('minLength', event.target.value)}
          />
          <FieldDescription>{t('passwordPolicy.form.minLengthHint')}</FieldDescription>
        </Field>
        <Field>
          <FieldLabel htmlFor="policy-max-length">{t('passwordPolicy.form.maxLength')}</FieldLabel>
          <Input
            id="policy-max-length"
            type="number"
            min={0}
            value={form.maxLength}
            onChange={(event) => onChange('maxLength', event.target.value)}
          />
          <FieldDescription>{t('passwordPolicy.form.maxLengthHint')}</FieldDescription>
        </Field>
      </FieldGroup>
    </section>
  );
}
