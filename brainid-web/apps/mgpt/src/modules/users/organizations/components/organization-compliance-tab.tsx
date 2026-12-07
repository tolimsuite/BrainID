import { useMemo } from 'react';

import { PlusIcon, Trash2Icon } from 'lucide-react';

import { Button, Field, FieldLabel, Input } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  CERT_FIELD_OPTIONS,
  CERT_USER_FIELD_OPTIONS,
  ENCRYPTED_FIELD_OPTIONS,
  MCP_APPROVAL_OPTIONS,
  type CertLoginPolicy,
  type EnterprisePolicy,
  type SoDRule
} from '../model';
import {
  CheckboxGroupSetting,
  SelectSetting,
  SettingsSection,
  TagsSetting,
  TextareaSetting,
  TextSetting,
  ToggleSetting
} from './organization-settings';

type OrganizationComplianceTabProps = {
  value: EnterprisePolicy;
  onChange<K extends keyof EnterprisePolicy>(key: K, value: EnterprisePolicy[K]): void;
};

export function OrganizationComplianceTab({ value, onChange }: OrganizationComplianceTabProps) {
  const { t } = useI18n();

  const encryptedOptions = useMemo(
    () =>
      ENCRYPTED_FIELD_OPTIONS.map((option) => ({ value: option.value, label: t(option.labelKey) })),
    [t]
  );
  const certFieldOptions = useMemo(
    () => CERT_FIELD_OPTIONS.map((option) => ({ value: option.value, label: t(option.labelKey) })),
    [t]
  );
  const certUserFieldOptions = useMemo(
    () =>
      CERT_USER_FIELD_OPTIONS.map((option) => ({ value: option.value, label: t(option.labelKey) })),
    [t]
  );
  const mcpApprovalOptions = useMemo(
    () =>
      MCP_APPROVAL_OPTIONS.map((option) => ({ value: option.value, label: t(option.labelKey) })),
    [t]
  );

  function patchCertLogin<K extends keyof CertLoginPolicy>(key: K, next: CertLoginPolicy[K]) {
    onChange('certLogin', { ...value.certLogin, [key]: next });
  }

  function patchRule(index: number, next: Partial<SoDRule>) {
    onChange(
      'sodRules',
      value.sodRules.map((rule, current) => (current === index ? { ...rule, ...next } : rule))
    );
  }

  return (
    <div className="space-y-6">
      <SettingsSection
        title={t('organizations.compliance.separationTitle')}
        description={t('organizations.compliance.separationDescription')}
      >
        <ToggleSetting
          label={t('organizations.compliance.separationOfDuties')}
          checked={value.separationOfDuties}
          onChange={(next) => onChange('separationOfDuties', next)}
          wide
        />
        {value.separationOfDuties ? (
          <>
            <TagsSetting
              label={t('organizations.compliance.systemAdmins')}
              value={value.systemAdmins}
              onChange={(next) => onChange('systemAdmins', next)}
            />
            <TagsSetting
              label={t('organizations.compliance.securityAdmins')}
              value={value.securityAdmins}
              onChange={(next) => onChange('securityAdmins', next)}
            />
            <TagsSetting
              label={t('organizations.compliance.auditAdmins')}
              value={value.auditAdmins}
              onChange={(next) => onChange('auditAdmins', next)}
              wide
            />
          </>
        ) : null}
      </SettingsSection>

      <SettingsSection title={t('organizations.compliance.recordsTitle')}>
        <ToggleSetting
          label={t('organizations.compliance.tamperProofRecords')}
          checked={value.tamperProofRecords}
          onChange={(next) => onChange('tamperProofRecords', next)}
        />
        <ToggleSetting
          label={t('organizations.compliance.recordConsents')}
          checked={value.recordConsents}
          onChange={(next) => onChange('recordConsents', next)}
        />
        <CheckboxGroupSetting
          label={t('organizations.compliance.encryptedFields')}
          value={value.encryptedFields}
          options={encryptedOptions}
          columns={2}
          onChange={(next) => onChange('encryptedFields', next)}
          wide
        />
      </SettingsSection>

      <SettingsSection
        title={t('organizations.compliance.certLoginTitle')}
        description={t('organizations.compliance.certLoginDescription')}
      >
        <ToggleSetting
          label={t('organizations.compliance.enableCertLogin')}
          checked={value.certLogin.enabled}
          onChange={(next) => patchCertLogin('enabled', next)}
          wide
        />
        {value.certLogin.enabled ? (
          <>
            <TextareaSetting
              label={t('organizations.compliance.trustedCas')}
              value={value.certLogin.trustedCas}
              rows={6}
              placeholder="-----BEGIN CERTIFICATE-----"
              onChange={(next) => patchCertLogin('trustedCas', next)}
              wide
            />
            <SelectSetting
              label={t('organizations.compliance.certField')}
              value={value.certLogin.certField}
              options={certFieldOptions}
              onChange={(next) => patchCertLogin('certField', next)}
            />
            <SelectSetting
              label={t('organizations.compliance.certUserField')}
              value={value.certLogin.userField}
              options={certUserFieldOptions}
              onChange={(next) => patchCertLogin('userField', next)}
            />
            <TextSetting
              label={t('organizations.compliance.crlUrl')}
              type="url"
              value={value.certLogin.crlUrl}
              placeholder="http://ca.example.com/crl/ca.crl"
              onChange={(next) => patchCertLogin('crlUrl', next)}
            />
            <TextSetting
              label={t('organizations.compliance.certLoginUrl')}
              type="url"
              value={value.certLogin.loginUrl}
              placeholder="https://door.example.com:18444/api/login/cert"
              onChange={(next) => patchCertLogin('loginUrl', next)}
            />
          </>
        ) : null}
      </SettingsSection>

      <SettingsSection
        title={t('organizations.compliance.sodTitle')}
        description={t('organizations.compliance.sodDescription')}
      >
        <div className="space-y-3 sm:col-span-2">
          {value.sodRules.map((rule, index) => (
            <div
              key={index}
              className="grid gap-3 rounded-lg border p-3 md:grid-cols-2 xl:grid-cols-[12rem_1fr_1fr_auto]"
            >
              <Field>
                <FieldLabel>{t('organizations.compliance.ruleName')}</FieldLabel>
                <Input
                  value={rule.name}
                  onChange={(event) => patchRule(index, { name: event.target.value })}
                />
              </Field>
              <TagsSetting
                label={t('organizations.compliance.ruleRoles')}
                value={rule.roles}
                onChange={(next) => patchRule(index, { roles: next })}
              />
              <TagsSetting
                label={t('organizations.compliance.ruleTools')}
                value={rule.tools}
                onChange={(next) => patchRule(index, { tools: next })}
              />
              <div className="flex items-end">
                <Button
                  type="button"
                  variant="ghost"
                  size="icon-sm"
                  className="text-destructive hover:text-destructive"
                  aria-label={t('organizations.compliance.removeRule')}
                  onClick={() =>
                    onChange(
                      'sodRules',
                      value.sodRules.filter((_, current) => current !== index)
                    )
                  }
                >
                  <Trash2Icon className="size-4" />
                </Button>
              </div>
            </div>
          ))}
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() =>
              onChange('sodRules', [...value.sodRules, { name: '', roles: [], tools: [] }])
            }
          >
            <PlusIcon className="size-3.5" />
            {t('organizations.compliance.addRule')}
          </Button>
        </div>
      </SettingsSection>

      <SettingsSection title={t('organizations.compliance.agentsTitle')}>
        <SelectSetting
          label={t('organizations.compliance.mcpApproval')}
          value={value.mcpApproval}
          options={mcpApprovalOptions}
          onChange={(next) => onChange('mcpApproval', next)}
          wide
        />
      </SettingsSection>
    </div>
  );
}
