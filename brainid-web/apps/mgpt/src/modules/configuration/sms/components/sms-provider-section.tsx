import { MessageSquareIcon } from 'lucide-react';

import {
  Field,
  FieldDescription,
  FieldGroup,
  FieldLabel,
  Input,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { SelectOption, SmsSettingsForm } from '../model';
import { SettingsSectionHeader } from './section-header';

interface SmsProviderSectionProps {
  form: SmsSettingsForm;
  providerItems: SelectOption[];
  statusItems: SelectOption[];
  onProviderChange: (value: string) => void;
  onProviderNameChange: (value: string) => void;
  onStatusChange: (value: string) => void;
}

export function SmsProviderSection({
  form,
  providerItems,
  statusItems,
  onProviderChange,
  onProviderNameChange,
  onStatusChange
}: SmsProviderSectionProps) {
  const { t } = useI18n();

  return (
    <section className="border-b p-5">
      <SettingsSectionHeader
        icon={MessageSquareIcon}
        title={t('smsSettings.sectionProvider')}
        description={t('smsSettings.sectionProviderDescription')}
      />
      <FieldGroup className="grid gap-4 sm:grid-cols-2">
        <Field>
          <FieldLabel>{t('smsSettings.form.provider')}</FieldLabel>
          <Select
            value={form.provider}
            onValueChange={(value) => {
              if (value) {
                onProviderChange(String(value));
              }
            }}
            items={providerItems}
          >
            <SelectTrigger className="w-full">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {providerItems.map((item) => (
                <SelectItem key={item.value} value={item.value}>
                  {item.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
          <FieldDescription>{t('smsSettings.form.providerHint')}</FieldDescription>
        </Field>
        <Field>
          <FieldLabel htmlFor="sms-provider-name">{t('smsSettings.form.providerName')}</FieldLabel>
          <Input
            id="sms-provider-name"
            value={form.providerName}
            onChange={(event) => onProviderNameChange(event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel>{t('smsSettings.form.status')}</FieldLabel>
          <Select
            value={form.status}
            onValueChange={(value) => {
              if (value) {
                onStatusChange(String(value));
              }
            }}
            items={statusItems}
          >
            <SelectTrigger className="w-full">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {statusItems.map((item) => (
                <SelectItem key={item.value} value={item.value}>
                  {item.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
          <FieldDescription>{t('smsSettings.form.statusHint')}</FieldDescription>
        </Field>
      </FieldGroup>
    </section>
  );
}
