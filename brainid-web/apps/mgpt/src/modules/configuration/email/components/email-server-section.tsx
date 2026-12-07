import { SendIcon } from 'lucide-react';

import {
  Checkbox,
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
import type { EmailSettingsForm, SelectOption } from '../model';
import { SettingsSectionHeader } from './section-header';

interface EmailServerSectionProps {
  form: EmailSettingsForm;
  protocolItems: SelectOption[];
  encodingItems: SelectOption[];
  onSmtpHostChange: (value: string) => void;
  onPortChange: (value: string) => void;
  onProtocolChange: (value: string) => void;
  onEncodingChange: (value: string) => void;
  onSslSwitchChange: (value: boolean) => void;
}

export function EmailServerSection({
  form,
  protocolItems,
  encodingItems,
  onSmtpHostChange,
  onPortChange,
  onProtocolChange,
  onEncodingChange,
  onSslSwitchChange
}: EmailServerSectionProps) {
  const { t } = useI18n();

  return (
    <section className="border-b p-5">
      <SettingsSectionHeader
        icon={SendIcon}
        title={t('emailSettings.sectionServer')}
        description={t('emailSettings.sectionServerDescription')}
      />
      <FieldGroup className="grid gap-4 sm:grid-cols-2">
        <Field className="sm:col-span-2">
          <FieldLabel htmlFor="email-smtp-host">{t('emailSettings.form.smtpHost')}</FieldLabel>
          <Input
            id="email-smtp-host"
            value={form.smtpHost}
            placeholder="smtp.example.com"
            className="font-mono"
            onChange={(event) => onSmtpHostChange(event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="email-port">{t('emailSettings.form.port')}</FieldLabel>
          <Input
            id="email-port"
            type="number"
            min={1}
            max={65535}
            value={form.port}
            onChange={(event) => onPortChange(event.target.value)}
          />
          <FieldDescription>{t('emailSettings.form.portHint')}</FieldDescription>
        </Field>
        <Field>
          <FieldLabel>{t('emailSettings.form.protocol')}</FieldLabel>
          <Select
            value={form.protocol}
            onValueChange={(value) => {
              if (value) {
                onProtocolChange(String(value));
              }
            }}
            items={protocolItems}
          >
            <SelectTrigger className="w-full">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {protocolItems.map((item) => (
                <SelectItem key={item.value} value={item.value}>
                  {item.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </Field>
        <Field>
          <FieldLabel>{t('emailSettings.form.encoding')}</FieldLabel>
          <Select
            value={form.encoding}
            onValueChange={(value) => {
              if (value) {
                onEncodingChange(String(value));
              }
            }}
            items={encodingItems}
          >
            <SelectTrigger className="w-full">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {encodingItems.map((item) => (
                <SelectItem key={item.value} value={item.value}>
                  {item.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </Field>
        <Field>
          <div className="flex h-9 items-center gap-2">
            <Checkbox
              id="email-ssl-switch"
              checked={form.sslSwitch}
              onCheckedChange={(value) => onSslSwitchChange(value === true)}
            />
            <label htmlFor="email-ssl-switch" className="cursor-pointer text-sm">
              {t('emailSettings.form.sslSwitch')}
            </label>
          </div>
          <FieldDescription>{t('emailSettings.form.sslHint')}</FieldDescription>
        </Field>
      </FieldGroup>
    </section>
  );
}
