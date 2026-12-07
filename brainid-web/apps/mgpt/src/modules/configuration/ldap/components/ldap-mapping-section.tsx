import { useMemo } from 'react';

import { ShieldCheckIcon } from 'lucide-react';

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
  SelectValue,
  Textarea
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { LdapForm, LdapFormChange } from '../model';
import { LdapSectionHeader } from './ldap-section-header';

interface LdapMappingSectionProps {
  form: LdapForm;
  onChange: LdapFormChange;
}

export function LdapMappingSection({ form, onChange }: LdapMappingSectionProps) {
  const { t } = useI18n();

  const mappingItems = useMemo(
    () => [
      { value: 'YES', label: t('ldap.booleans.yes') },
      { value: 'NO', label: t('ldap.booleans.no') }
    ],
    [t]
  );

  return (
    <section className="border-b p-5">
      <LdapSectionHeader
        icon={ShieldCheckIcon}
        title={t('ldap.sectionMapping')}
        description={t('ldap.sectionMappingDescription')}
      />
      <FieldGroup className="grid gap-4 sm:grid-cols-2">
        <Field>
          <FieldLabel>{t('ldap.form.accountMapping')}</FieldLabel>
          <Select
            value={form.accountMapping}
            onValueChange={(value) => {
              if (value) {
                onChange('accountMapping', String(value));
              }
            }}
            items={mappingItems}
          >
            <SelectTrigger className="w-full">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {mappingItems.map((item) => (
                <SelectItem key={item.value} value={item.value}>
                  {item.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
          <FieldDescription>{t('ldap.form.accountMappingHint')}</FieldDescription>
        </Field>
        <Field>
          <div className="flex h-9 items-center gap-2">
            <Checkbox
              id="ldap-ssl-switch"
              checked={form.sslSwitch}
              onCheckedChange={(value) => onChange('sslSwitch', value === true)}
            />
            <label htmlFor="ldap-ssl-switch" className="cursor-pointer text-sm">
              {t('ldap.form.sslSwitch')}
            </label>
          </div>
          <FieldDescription>{t('ldap.form.sslHint')}</FieldDescription>
        </Field>
        <Field>
          <FieldLabel htmlFor="ldap-trust-store">{t('ldap.form.trustStore')}</FieldLabel>
          <Input
            id="ldap-trust-store"
            value={form.trustStore}
            placeholder="/etc/brainid/truststore.jks"
            className="font-mono"
            onChange={(event) => onChange('trustStore', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="ldap-trust-store-password">
            {t('ldap.form.trustStorePassword')}
          </FieldLabel>
          <Input
            id="ldap-trust-store-password"
            type="password"
            value={form.trustStorePassword}
            autoComplete="new-password"
            onChange={(event) => onChange('trustStorePassword', event.target.value)}
          />
        </Field>
        <Field className="sm:col-span-2">
          <FieldLabel htmlFor="ldap-description">{t('ldap.form.note')}</FieldLabel>
          <Textarea
            id="ldap-description"
            value={form.description}
            onChange={(event) => onChange('description', event.target.value)}
          />
        </Field>
      </FieldGroup>
    </section>
  );
}
