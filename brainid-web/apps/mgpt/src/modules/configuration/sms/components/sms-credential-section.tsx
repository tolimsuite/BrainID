import { SmartphoneIcon } from 'lucide-react';

import { Field, FieldDescription, FieldGroup, FieldLabel, Input } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { SmsSettingsForm } from '../model';
import { SettingsSectionHeader } from './section-header';

interface SmsCredentialSectionProps {
  form: SmsSettingsForm;
  isEmailProvider: boolean;
  needsSignName: boolean;
  needsSdkAppId: boolean;
  onAppKeyChange: (value: string) => void;
  onAppSecretChange: (value: string) => void;
  onTemplateIdChange: (value: string) => void;
  onSignNameChange: (value: string) => void;
  onSmsSdkAppIdChange: (value: string) => void;
}

export function SmsCredentialSection({
  form,
  isEmailProvider,
  needsSignName,
  needsSdkAppId,
  onAppKeyChange,
  onAppSecretChange,
  onTemplateIdChange,
  onSignNameChange,
  onSmsSdkAppIdChange
}: SmsCredentialSectionProps) {
  const { t } = useI18n();

  return (
    <section className="border-b p-5">
      <SettingsSectionHeader
        icon={SmartphoneIcon}
        title={t('smsSettings.sectionCredential')}
        description={t('smsSettings.sectionCredentialDescription')}
      />
      {isEmailProvider ? (
        <p className="rounded-lg bg-muted/40 p-4 text-sm text-muted-foreground">
          {t('smsSettings.form.emailProviderHint')}
        </p>
      ) : (
        <FieldGroup className="grid gap-4 sm:grid-cols-2">
          <Field>
            <FieldLabel htmlFor="sms-app-key">{t('smsSettings.form.appKey')}</FieldLabel>
            <Input
              id="sms-app-key"
              value={form.appKey}
              autoComplete="off"
              className="font-mono"
              onChange={(event) => onAppKeyChange(event.target.value)}
            />
          </Field>
          <Field>
            <FieldLabel htmlFor="sms-app-secret">{t('smsSettings.form.appSecret')}</FieldLabel>
            <Input
              id="sms-app-secret"
              type="password"
              value={form.appSecret}
              autoComplete="new-password"
              onChange={(event) => onAppSecretChange(event.target.value)}
            />
            <FieldDescription>{t('smsSettings.form.appSecretHint')}</FieldDescription>
          </Field>
          <Field>
            <FieldLabel htmlFor="sms-template-id">{t('smsSettings.form.templateId')}</FieldLabel>
            <Input
              id="sms-template-id"
              value={form.templateId}
              className="font-mono"
              onChange={(event) => onTemplateIdChange(event.target.value)}
            />
          </Field>
          {needsSignName ? (
            <Field>
              <FieldLabel htmlFor="sms-sign-name">{t('smsSettings.form.signName')}</FieldLabel>
              <Input
                id="sms-sign-name"
                value={form.signName}
                onChange={(event) => onSignNameChange(event.target.value)}
              />
            </Field>
          ) : null}
          {needsSdkAppId ? (
            <Field>
              <FieldLabel htmlFor="sms-sdk-app-id">{t('smsSettings.form.smsSdkAppId')}</FieldLabel>
              <Input
                id="sms-sdk-app-id"
                value={form.smsSdkAppId}
                className="font-mono"
                onChange={(event) => onSmsSdkAppIdChange(event.target.value)}
              />
              <FieldDescription>{t('smsSettings.form.smsSdkAppIdHint')}</FieldDescription>
            </Field>
          ) : null}
        </FieldGroup>
      )}
    </section>
  );
}
