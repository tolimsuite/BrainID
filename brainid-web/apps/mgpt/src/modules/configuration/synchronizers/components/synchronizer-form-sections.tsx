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
import type { FormState } from '../synchronizer-form';

type Option = { value: string; label: string };

type SectionProps = {
  form: FormState;
  onFieldChange<K extends keyof FormState>(key: K, value: FormState[K]): void;
};

type BasicSectionProps = SectionProps & {
  sourceTypeItems: Option[];
  serviceItems: Option[];
  statusItems: Option[];
};

export function BasicSection({
  form,
  onFieldChange,
  sourceTypeItems,
  serviceItems,
  statusItems
}: BasicSectionProps) {
  const { t } = useI18n();

  return (
    <section className="space-y-3">
      <h3 className="font-heading text-sm font-semibold">{t('synchronizers.form.sectionBasic')}</h3>
      <FieldGroup className="grid gap-4 sm:grid-cols-2">
        <Field>
          <FieldLabel htmlFor="synchronizer-name">{t('synchronizers.form.name')}</FieldLabel>
          <Input
            id="synchronizer-name"
            value={form.name}
            onChange={(event) => onFieldChange('name', event.target.value)}
            required
          />
        </Field>
        <Field>
          <FieldLabel>{t('synchronizers.form.sourceType')}</FieldLabel>
          <Select
            value={form.sourceType}
            onValueChange={(value) => {
              if (value) {
                onFieldChange('sourceType', String(value));
              }
            }}
            items={sourceTypeItems}
          >
            <SelectTrigger className="w-full">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {sourceTypeItems.map((item) => (
                <SelectItem key={item.value} value={item.value}>
                  {item.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </Field>
        <Field>
          <FieldLabel>{t('synchronizers.form.service')}</FieldLabel>
          <Select
            value={form.service}
            onValueChange={(value) => {
              if (value) {
                onFieldChange('service', String(value));
              }
            }}
            items={serviceItems}
          >
            <SelectTrigger className="w-full">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {serviceItems.map((item) => (
                <SelectItem key={item.value} value={item.value}>
                  {item.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
          <FieldDescription>{t('synchronizers.form.serviceHint')}</FieldDescription>
        </Field>
        <Field>
          <FieldLabel>{t('synchronizers.form.status')}</FieldLabel>
          <Select
            value={form.status}
            onValueChange={(value) => {
              if (value) {
                onFieldChange('status', String(value));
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
        </Field>
        <Field className="sm:col-span-2">
          <FieldLabel htmlFor="synchronizer-scheduler">
            {t('synchronizers.form.scheduler')}
          </FieldLabel>
          <Input
            id="synchronizer-scheduler"
            value={form.scheduler}
            placeholder="0 0 2 * * ?"
            className="font-mono"
            onChange={(event) => onFieldChange('scheduler', event.target.value)}
          />
          <FieldDescription>{t('synchronizers.form.schedulerHint')}</FieldDescription>
        </Field>
        <Field className="sm:col-span-2">
          <FieldLabel htmlFor="synchronizer-description">{t('synchronizers.form.note')}</FieldLabel>
          <Textarea
            id="synchronizer-description"
            value={form.description}
            onChange={(event) => onFieldChange('description', event.target.value)}
          />
        </Field>
      </FieldGroup>
    </section>
  );
}

type ConnectionSectionProps = SectionProps & {
  detailLoading: boolean;
};

export function ConnectionSection({ form, onFieldChange, detailLoading }: ConnectionSectionProps) {
  const { t } = useI18n();

  return (
    <section className="space-y-3">
      <h3 className="font-heading text-sm font-semibold">
        {t('synchronizers.form.sectionConnection')}
      </h3>
      <FieldGroup className="grid gap-4 sm:grid-cols-2">
        <Field>
          <FieldLabel htmlFor="synchronizer-provider-url">
            {t('synchronizers.form.providerUrl')}
          </FieldLabel>
          <Input
            id="synchronizer-provider-url"
            value={form.providerUrl}
            placeholder="ldap://ldap.example.com:389"
            onChange={(event) => onFieldChange('providerUrl', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="synchronizer-driver-class">
            {t('synchronizers.form.driverClass')}
          </FieldLabel>
          <Input
            id="synchronizer-driver-class"
            value={form.driverClass}
            placeholder="com.mysql.cj.jdbc.Driver"
            className="font-mono"
            onChange={(event) => onFieldChange('driverClass', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="synchronizer-principal">
            {t('synchronizers.form.principal')}
          </FieldLabel>
          <Input
            id="synchronizer-principal"
            value={form.principal}
            autoComplete="off"
            onChange={(event) => onFieldChange('principal', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="synchronizer-credentials">
            {t('synchronizers.form.credentials')}
          </FieldLabel>
          <Input
            id="synchronizer-credentials"
            type="password"
            value={form.credentials}
            autoComplete="new-password"
            disabled={detailLoading}
            onChange={(event) => onFieldChange('credentials', event.target.value)}
          />
          <FieldDescription>{t('synchronizers.form.credentialsHint')}</FieldDescription>
        </Field>
        <Field>
          <FieldLabel htmlFor="synchronizer-msad-domain">
            {t('synchronizers.form.msadDomain')}
          </FieldLabel>
          <Input
            id="synchronizer-msad-domain"
            value={form.msadDomain}
            placeholder={t('synchronizers.form.msadDomainPlaceholder')}
            onChange={(event) => onFieldChange('msadDomain', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="synchronizer-trust-store">
            {t('synchronizers.form.trustStore')}
          </FieldLabel>
          <Input
            id="synchronizer-trust-store"
            value={form.trustStore}
            placeholder="/etc/brainid/truststore.jks"
            className="font-mono"
            onChange={(event) => onFieldChange('trustStore', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="synchronizer-trust-store-password">
            {t('synchronizers.form.trustStorePassword')}
          </FieldLabel>
          <Input
            id="synchronizer-trust-store-password"
            type="password"
            value={form.trustStorePassword}
            autoComplete="new-password"
            onChange={(event) => onFieldChange('trustStorePassword', event.target.value)}
          />
        </Field>
        <Field>
          <div className="flex h-9 items-center gap-2">
            <Checkbox
              id="synchronizer-ssl-switch"
              checked={form.sslSwitch}
              onCheckedChange={(value) => onFieldChange('sslSwitch', value === true)}
            />
            <label htmlFor="synchronizer-ssl-switch" className="cursor-pointer text-sm">
              {t('synchronizers.form.sslSwitch')}
            </label>
          </div>
          <FieldDescription>{t('synchronizers.form.sslHint')}</FieldDescription>
        </Field>
      </FieldGroup>
    </section>
  );
}

export function RulesSection({ form, onFieldChange }: SectionProps) {
  const { t } = useI18n();

  return (
    <section className="space-y-3">
      <h3 className="font-heading text-sm font-semibold">{t('synchronizers.form.sectionRules')}</h3>
      <FieldGroup className="grid gap-4 sm:grid-cols-2">
        <Field>
          <FieldLabel htmlFor="synchronizer-user-basedn">
            {t('synchronizers.form.userBasedn')}
          </FieldLabel>
          <Input
            id="synchronizer-user-basedn"
            value={form.userBasedn}
            placeholder="ou=users,dc=example,dc=com"
            className="font-mono"
            onChange={(event) => onFieldChange('userBasedn', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="synchronizer-user-filters">
            {t('synchronizers.form.userFilters')}
          </FieldLabel>
          <Input
            id="synchronizer-user-filters"
            value={form.userFilters}
            placeholder="(objectClass=person)"
            className="font-mono"
            onChange={(event) => onFieldChange('userFilters', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="synchronizer-org-basedn">
            {t('synchronizers.form.orgBasedn')}
          </FieldLabel>
          <Input
            id="synchronizer-org-basedn"
            value={form.orgBasedn}
            placeholder="ou=groups,dc=example,dc=com"
            className="font-mono"
            onChange={(event) => onFieldChange('orgBasedn', event.target.value)}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="synchronizer-org-filters">
            {t('synchronizers.form.orgFilters')}
          </FieldLabel>
          <Input
            id="synchronizer-org-filters"
            value={form.orgFilters}
            placeholder="(objectClass=groupOfNames)"
            className="font-mono"
            onChange={(event) => onFieldChange('orgFilters', event.target.value)}
          />
        </Field>
      </FieldGroup>
    </section>
  );
}
