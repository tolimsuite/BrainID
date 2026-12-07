import { TimerIcon } from 'lucide-react';

import { Field, FieldDescription, FieldGroup, FieldLabel, Input } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { PasswordPolicyForm, PasswordPolicyFormChange } from '../model';
import { PasswordPolicySectionHeader } from './password-policy-section-header';

interface PasswordPolicyLockoutSectionProps {
  form: PasswordPolicyForm;
  onChange: PasswordPolicyFormChange;
}

export function PasswordPolicyLockoutSection({
  form,
  onChange
}: PasswordPolicyLockoutSectionProps) {
  const { t } = useI18n();

  return (
    <section className="p-5">
      <PasswordPolicySectionHeader
        icon={TimerIcon}
        title={t('passwordPolicy.sectionLockout')}
        description={t('passwordPolicy.sectionLockoutDescription')}
      />
      <FieldGroup className="grid gap-4 sm:grid-cols-2">
        <Field>
          <FieldLabel htmlFor="policy-attempts">{t('passwordPolicy.form.attempts')}</FieldLabel>
          <Input
            id="policy-attempts"
            type="number"
            min={0}
            value={form.attempts}
            onChange={(event) => onChange('attempts', event.target.value)}
          />
          <FieldDescription>{t('passwordPolicy.form.attemptsHint')}</FieldDescription>
        </Field>
        <Field>
          <FieldLabel htmlFor="policy-duration">{t('passwordPolicy.form.duration')}</FieldLabel>
          <Input
            id="policy-duration"
            type="number"
            min={0}
            value={form.duration}
            onChange={(event) => onChange('duration', event.target.value)}
          />
          <FieldDescription>{t('passwordPolicy.form.durationHint')}</FieldDescription>
        </Field>
        <Field>
          <FieldLabel htmlFor="policy-expiration">{t('passwordPolicy.form.expiration')}</FieldLabel>
          <Input
            id="policy-expiration"
            type="number"
            min={0}
            value={form.expiration}
            onChange={(event) => onChange('expiration', event.target.value)}
          />
          <FieldDescription>{t('passwordPolicy.form.expirationHint')}</FieldDescription>
        </Field>
        <Field>
          <FieldLabel htmlFor="policy-history">{t('passwordPolicy.form.history')}</FieldLabel>
          <Input
            id="policy-history"
            type="number"
            min={0}
            value={form.history}
            onChange={(event) => onChange('history', event.target.value)}
          />
          <FieldDescription>{t('passwordPolicy.form.historyHint')}</FieldDescription>
        </Field>
      </FieldGroup>
    </section>
  );
}
