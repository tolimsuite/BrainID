import { Field, FieldDescription, FieldGroup, FieldLabel, Textarea } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { SmsSettingsForm } from '../model';

interface SmsMessageSectionProps {
  form: SmsSettingsForm;
  onMessageChange: (value: string) => void;
  onDescriptionChange: (value: string) => void;
}

export function SmsMessageSection({
  form,
  onMessageChange,
  onDescriptionChange
}: SmsMessageSectionProps) {
  const { t } = useI18n();

  return (
    <section className="p-5">
      <FieldGroup className="grid gap-4 sm:grid-cols-2">
        <Field className="sm:col-span-2">
          <FieldLabel htmlFor="sms-message">{t('smsSettings.form.message')}</FieldLabel>
          <Textarea
            id="sms-message"
            value={form.message}
            placeholder={t('smsSettings.form.messagePlaceholder')}
            onChange={(event) => onMessageChange(event.target.value)}
          />
          <FieldDescription>{t('smsSettings.form.messageHint')}</FieldDescription>
        </Field>
        <Field className="sm:col-span-2">
          <FieldLabel htmlFor="sms-description">{t('smsSettings.form.note')}</FieldLabel>
          <Textarea
            id="sms-description"
            value={form.description}
            onChange={(event) => onDescriptionChange(event.target.value)}
          />
        </Field>
      </FieldGroup>
    </section>
  );
}
