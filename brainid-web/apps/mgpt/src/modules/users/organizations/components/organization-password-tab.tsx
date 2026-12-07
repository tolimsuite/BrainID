import { useMemo } from 'react';

import { useI18n } from '../../../../i18n';
import {
  OBFUSCATOR_TYPE_OPTIONS,
  PASSWORD_OPTION_KEYS,
  PASSWORD_TYPE_OPTIONS,
  type PasswordPolicy
} from '../model';
import {
  CheckboxGroupSetting,
  NumberSetting,
  SelectSetting,
  SettingsSection,
  TextSetting
} from './organization-settings';

type OrganizationPasswordTabProps = {
  value: PasswordPolicy;
  onChange<K extends keyof PasswordPolicy>(key: K, value: PasswordPolicy[K]): void;
};

export function OrganizationPasswordTab({ value, onChange }: OrganizationPasswordTabProps) {
  const { t } = useI18n();

  const typeOptions = useMemo(
    () => PASSWORD_TYPE_OPTIONS.map((option) => ({ value: option, label: option })),
    []
  );
  const obfuscatorOptions = useMemo(
    () => OBFUSCATOR_TYPE_OPTIONS.map((option) => ({ value: option, label: option })),
    []
  );
  const complexityOptions = useMemo(
    () =>
      PASSWORD_OPTION_KEYS.map((option) => ({
        value: option,
        label: t(`organizations.password.options.${option}`)
      })),
    [t]
  );

  return (
    <div className="space-y-6">
      <SettingsSection
        title={t('organizations.password.policyTitle')}
        description={t('organizations.password.policyDescription')}
      >
        <SelectSetting
          label={t('organizations.password.type')}
          value={value.passwordType}
          options={typeOptions}
          onChange={(next) => onChange('passwordType', next)}
          description={t('organizations.password.typeDescription')}
        />
        <TextSetting
          label={t('organizations.password.salt')}
          value={value.passwordSalt}
          onChange={(next) => onChange('passwordSalt', next)}
        />
        <CheckboxGroupSetting
          label={t('organizations.password.complexityOptions')}
          value={value.passwordOptions}
          options={complexityOptions}
          columns={2}
          onChange={(next) => onChange('passwordOptions', next)}
          wide
        />
        <SelectSetting
          label={t('organizations.password.obfuscatorType')}
          value={value.passwordObfuscatorType}
          options={obfuscatorOptions}
          onChange={(next) => onChange('passwordObfuscatorType', next)}
          description={t('organizations.password.obfuscatorDescription')}
        />
        {value.passwordObfuscatorType !== 'Plain' ? (
          <TextSetting
            label={t('organizations.password.obfuscatorKey')}
            type="password"
            value={value.passwordObfuscatorKey}
            onChange={(next) => onChange('passwordObfuscatorKey', next)}
          />
        ) : null}
      </SettingsSection>

      <SettingsSection title={t('organizations.password.defaultsTitle')}>
        <TextSetting
          label={t('organizations.password.masterPassword')}
          type="password"
          value={value.masterPassword}
          onChange={(next) => onChange('masterPassword', next)}
        />
        <TextSetting
          label={t('organizations.password.defaultPassword')}
          value={value.defaultPassword}
          onChange={(next) => onChange('defaultPassword', next)}
        />
        <TextSetting
          label={t('organizations.password.masterVerificationCode')}
          value={value.masterVerificationCode}
          onChange={(next) => onChange('masterVerificationCode', next)}
          wide
        />
      </SettingsSection>

      <SettingsSection title={t('organizations.password.expiryTitle')}>
        <NumberSetting
          label={t('organizations.password.expireDays')}
          value={value.passwordExpireDays}
          onChange={(next) => onChange('passwordExpireDays', next)}
        />
        <NumberSetting
          label={t('organizations.password.historyCount')}
          value={value.passwordHistoryCount}
          max={24}
          onChange={(next) => onChange('passwordHistoryCount', next)}
        />
        <NumberSetting
          label={t('organizations.password.mfaRememberHours')}
          value={value.mfaRememberInHours}
          onChange={(next) => onChange('mfaRememberInHours', next)}
          wide
        />
      </SettingsSection>
    </div>
  );
}
