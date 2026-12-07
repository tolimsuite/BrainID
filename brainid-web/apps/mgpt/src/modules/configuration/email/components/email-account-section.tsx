import { MailIcon } from 'lucide-react';

import { Field, FieldDescription, FieldGroup, FieldLabel, Input } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { EmailSettingsForm } from '../model';
import { SettingsSectionHeader } from './section-header';

interface EmailAccountSectionProps {
  form: EmailSettingsForm;
  onAccountChange: (value: string) => void;
  onCredentialsChange: (value: string) => void;
  onSenderChange: (value: string) => void;
}

export function EmailAccountSection({
  form,
  onAccountChange,
  onCredentialsChange,
  onSenderChange
}: EmailAccountSectionProps) {
  const { t } = useI18n();

  return (
    <section className="border-b p-5">
      <SettingsSectionHeader
        icon={MailIcon}
        title={t('emailSettings.sectionAccount')}
        description={t('emailSettings.sectionAccountDescription')}
      />
      <FieldGroup className="grid gap-4 sm:grid-cols-2">
        <Field>
          <FieldLabel htmlFor="email-account">{t('emailSettings.form.account')}</FieldLabel>
          <Input
            id="email-account"
            value={form.account}
            placeholder="no-reply@example.com"
            autoComplete="off"
            onChange={(event) => onAccountChange(event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="email-credentials">{t('emailSettings.form.credentials')}</FieldLabel>
          <Input
            id="email-credentials"
            type="password"
            value={form.credentials}
            autoComplete="new-password"
            onChange={(event) => onCredentialsChange(event.target.value)}
          />
          <FieldDescription>{t('emailSettings.form.credentialsHint')}</FieldDescription>
        </Field>
        <Field className="sm:col-span-2">
          <FieldLabel htmlFor="email-sender">{t('emailSettings.form.sender')}</FieldLabel>
          <Input
            id="email-sender"
            value={form.sender}
            placeholder={t('emailSettings.form.senderPlaceholder')}
            onChange={(event) => onSenderChange(event.target.value)}
          />
          <FieldDescription>{t('emailSettings.form.senderHint')}</FieldDescription>
        </Field>
      </FieldGroup>
    </section>
  );
}
