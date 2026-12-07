import { useMemo } from 'react';

import { NetworkIcon } from 'lucide-react';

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
import { PRODUCT_OPTIONS, STATUS_ACTIVE, STATUS_DISABLED } from '../model';
import type { LdapForm, LdapFormChange } from '../model';
import { LdapSectionHeader } from './ldap-section-header';

interface LdapBasicSectionProps {
  form: LdapForm;
  onChange: LdapFormChange;
}

export function LdapBasicSection({ form, onChange }: LdapBasicSectionProps) {
  const { t } = useI18n();

  const productItems = useMemo(
    () => PRODUCT_OPTIONS.map((item) => ({ value: item.value, label: t(item.labelKey) })),
    [t]
  );

  const statusItems = useMemo(
    () => [
      { value: STATUS_ACTIVE, label: t('ldap.status.active') },
      { value: STATUS_DISABLED, label: t('ldap.status.disabled') }
    ],
    [t]
  );

  return (
    <section className="border-b p-5">
      <LdapSectionHeader
        icon={NetworkIcon}
        title={t('ldap.sectionBasic')}
        description={t('ldap.sectionBasicDescription')}
      />
      <FieldGroup className="grid gap-4 sm:grid-cols-2">
        <Field>
          <FieldLabel>{t('ldap.form.product')}</FieldLabel>
          <Select
            value={form.product}
            onValueChange={(value) => {
              if (value) {
                onChange('product', String(value));
              }
            }}
            items={productItems}
          >
            <SelectTrigger className="w-full">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {productItems.map((item) => (
                <SelectItem key={item.value} value={item.value}>
                  {item.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
          <FieldDescription>{t('ldap.form.productHint')}</FieldDescription>
        </Field>
        <Field>
          <FieldLabel>{t('ldap.form.status')}</FieldLabel>
          <Select
            value={form.status}
            onValueChange={(value) => {
              if (value) {
                onChange('status', String(value));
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
          <FieldDescription>{t('ldap.form.statusHint')}</FieldDescription>
        </Field>
        <Field className="sm:col-span-2">
          <FieldLabel htmlFor="ldap-provider-url">{t('ldap.form.providerUrl')}</FieldLabel>
          <Input
            id="ldap-provider-url"
            value={form.providerUrl}
            placeholder={t('ldap.form.providerUrlPlaceholder')}
            className="font-mono"
            onChange={(event) => onChange('providerUrl', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="ldap-principal">{t('ldap.form.principal')}</FieldLabel>
          <Input
            id="ldap-principal"
            value={form.principal}
            autoComplete="off"
            onChange={(event) => onChange('principal', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="ldap-credentials">{t('ldap.form.credentials')}</FieldLabel>
          <Input
            id="ldap-credentials"
            type="password"
            value={form.credentials}
            autoComplete="new-password"
            onChange={(event) => onChange('credentials', event.target.value)}
          />
          <FieldDescription>{t('ldap.form.credentialsHint')}</FieldDescription>
        </Field>
        <Field>
          <FieldLabel htmlFor="ldap-basedn">{t('ldap.form.basedn')}</FieldLabel>
          <Input
            id="ldap-basedn"
            value={form.basedn}
            placeholder={t('ldap.form.basednPlaceholder')}
            className="font-mono"
            onChange={(event) => onChange('basedn', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="ldap-filters">{t('ldap.form.filters')}</FieldLabel>
          <Input
            id="ldap-filters"
            value={form.filters}
            placeholder={t('ldap.form.filtersPlaceholder')}
            className="font-mono"
            onChange={(event) => onChange('filters', event.target.value)}
          />
          <FieldDescription>{t('ldap.form.filtersHint')}</FieldDescription>
        </Field>
        <Field>
          <FieldLabel htmlFor="ldap-msad-domain">{t('ldap.form.msadDomain')}</FieldLabel>
          <Input
            id="ldap-msad-domain"
            value={form.msadDomain}
            placeholder={t('ldap.form.msadDomainPlaceholder')}
            onChange={(event) => onChange('msadDomain', event.target.value)}
          />
          <FieldDescription>{t('ldap.form.msadDomainHint')}</FieldDescription>
        </Field>
      </FieldGroup>
    </section>
  );
}
