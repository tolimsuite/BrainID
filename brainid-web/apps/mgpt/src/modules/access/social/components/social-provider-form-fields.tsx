import { useMemo } from 'react';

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
import { STATUS_ACTIVE, STATUS_DISABLED, socialProviderFormItems, type FormState } from '../model';

type SocialProviderFormFieldsProps = {
  form: FormState;
  detailLoading: boolean;
  onFieldChange: <K extends keyof FormState>(key: K, value: FormState[K]) => void;
};

export function SocialProviderFormFields({
  form,
  detailLoading,
  onFieldChange
}: SocialProviderFormFieldsProps) {
  const { t } = useI18n();

  const providerItems = useMemo(
    () => socialProviderFormItems(form.provider, t),
    [form.provider, t]
  );

  const statusItems = useMemo(
    () => [
      { value: String(STATUS_ACTIVE), label: t('socialServices.status.active') },
      { value: String(STATUS_DISABLED), label: t('socialServices.status.disabled') }
    ],
    [t]
  );

  return (
    <div className="min-h-0 flex-1 space-y-6 overflow-y-auto overscroll-contain p-4">
      <section className="space-y-3">
        <h3 className="font-heading text-sm font-semibold">
          {t('socialServices.form.sectionBasic')}
        </h3>
        <FieldGroup className="grid gap-4 sm:grid-cols-2">
          <Field>
            <FieldLabel>{t('socialServices.form.provider')}</FieldLabel>
            <Select
              value={form.provider}
              onValueChange={(value) => {
                if (value) {
                  onFieldChange('provider', String(value));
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
          </Field>
          <Field>
            <FieldLabel htmlFor="social-provider-name">
              {t('socialServices.form.providerName')}
            </FieldLabel>
            <Input
              id="social-provider-name"
              value={form.providerName}
              onChange={(event) => onFieldChange('providerName', event.target.value)}
              required
            />
          </Field>
          <Field className="sm:col-span-2">
            <FieldLabel htmlFor="social-provider-icon">{t('socialServices.form.icon')}</FieldLabel>
            <Input
              id="social-provider-icon"
              value={form.icon}
              placeholder="https://static.example.com/wecom.svg"
              onChange={(event) => onFieldChange('icon', event.target.value)}
            />
            <FieldDescription>{t('socialServices.form.iconHint')}</FieldDescription>
          </Field>
        </FieldGroup>
      </section>

      <section className="space-y-3">
        <h3 className="font-heading text-sm font-semibold">
          {t('socialServices.form.sectionCredential')}
        </h3>
        <FieldGroup className="grid gap-4 sm:grid-cols-2">
          <Field>
            <FieldLabel htmlFor="social-provider-client-id">
              {t('socialServices.form.clientId')}
            </FieldLabel>
            <Input
              id="social-provider-client-id"
              value={form.clientId}
              autoComplete="off"
              className="font-mono"
              onChange={(event) => onFieldChange('clientId', event.target.value)}
              required
            />
          </Field>
          <Field>
            <FieldLabel htmlFor="social-provider-client-secret">
              {t('socialServices.form.clientSecret')}
            </FieldLabel>
            <Input
              id="social-provider-client-secret"
              type="password"
              value={form.clientSecret}
              autoComplete="new-password"
              disabled={detailLoading}
              onChange={(event) => onFieldChange('clientSecret', event.target.value)}
            />
            <FieldDescription>{t('socialServices.form.clientSecretHint')}</FieldDescription>
          </Field>
          <Field className="sm:col-span-2">
            <FieldLabel htmlFor="social-provider-agent-id">
              {t('socialServices.form.agentId')}
            </FieldLabel>
            <Input
              id="social-provider-agent-id"
              value={form.agentId}
              className="font-mono"
              onChange={(event) => onFieldChange('agentId', event.target.value)}
            />
            <FieldDescription>{t('socialServices.form.agentIdHint')}</FieldDescription>
          </Field>
        </FieldGroup>
      </section>

      <section className="space-y-3">
        <h3 className="font-heading text-sm font-semibold">
          {t('socialServices.form.sectionPolicy')}
        </h3>
        <FieldGroup className="grid gap-4 sm:grid-cols-2">
          <Field>
            <FieldLabel htmlFor="social-provider-sort">
              {t('socialServices.form.sortIndex')}
            </FieldLabel>
            <Input
              id="social-provider-sort"
              type="number"
              min={0}
              value={form.sortIndex}
              onChange={(event) => onFieldChange('sortIndex', event.target.value)}
            />
            <FieldDescription>{t('socialServices.form.sortIndexHint')}</FieldDescription>
          </Field>
          <Field>
            <FieldLabel>{t('socialServices.form.status')}</FieldLabel>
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
          <Field>
            <div className="flex h-9 items-center gap-2">
              <Checkbox
                id="social-provider-display"
                checked={form.display}
                onCheckedChange={(value) => onFieldChange('display', value === true)}
              />
              <label htmlFor="social-provider-display" className="cursor-pointer text-sm">
                {t('socialServices.form.display')}
              </label>
            </div>
            <FieldDescription>{t('socialServices.form.displayHint')}</FieldDescription>
          </Field>
          <Field>
            <div className="flex h-9 items-center gap-2">
              <Checkbox
                id="social-provider-scan"
                checked={form.scanCode}
                onCheckedChange={(value) => onFieldChange('scanCode', value === true)}
              />
              <label htmlFor="social-provider-scan" className="cursor-pointer text-sm">
                {t('socialServices.form.scanCode')}
              </label>
            </div>
            <FieldDescription>{t('socialServices.form.scanCodeHint')}</FieldDescription>
          </Field>
        </FieldGroup>
      </section>
    </div>
  );
}
