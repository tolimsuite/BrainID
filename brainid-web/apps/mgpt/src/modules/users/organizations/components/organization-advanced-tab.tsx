import { useMemo } from 'react';

import { useI18n } from '../../../../i18n';
import {
  ACCOUNT_MENU_OPTIONS,
  DCR_POLICY_OPTIONS,
  TOKEN_FORMAT_OPTIONS,
  type AdvancedPolicy
} from '../model';
import {
  NumberSetting,
  SelectSetting,
  SettingsSection,
  TagsSetting,
  TextSetting,
  ToggleSetting
} from './organization-settings';

type OrganizationAdvancedTabProps = {
  value: AdvancedPolicy;
  onChange<K extends keyof AdvancedPolicy>(key: K, value: AdvancedPolicy[K]): void;
};

export function OrganizationAdvancedTab({ value, onChange }: OrganizationAdvancedTabProps) {
  const { t } = useI18n();

  const tokenFormatOptions = useMemo(
    () => TOKEN_FORMAT_OPTIONS.map((option) => ({ value: option, label: option })),
    []
  );
  const accountMenuOptions = useMemo(
    () =>
      ACCOUNT_MENU_OPTIONS.map((option) => ({ value: option.value, label: t(option.labelKey) })),
    [t]
  );
  const dcrPolicyOptions = useMemo(
    () => DCR_POLICY_OPTIONS.map((option) => ({ value: option.value, label: t(option.labelKey) })),
    [t]
  );

  return (
    <div className="space-y-6">
      <SettingsSection title={t('organizations.advanced.tokenTitle')}>
        <SelectSetting
          label={t('organizations.advanced.defaultTokenFormat')}
          value={value.defaultTokenFormat}
          options={tokenFormatOptions}
          onChange={(next) => onChange('defaultTokenFormat', next)}
        />
        <TagsSetting
          label={t('organizations.advanced.defaultTokenFields')}
          value={value.defaultTokenFields}
          placeholder={t('organizations.advanced.defaultTokenFieldPlaceholder')}
          onChange={(next) => onChange('defaultTokenFields', next)}
          wide
        />
      </SettingsSection>

      <SettingsSection title={t('organizations.advanced.profileTitle')}>
        <ToggleSetting
          label={t('organizations.advanced.isProfilePublic')}
          checked={value.isProfilePublic}
          onChange={(next) => onChange('isProfilePublic', next)}
        />
        <ToggleSetting
          label={t('organizations.advanced.useEmailAsUsername')}
          checked={value.useEmailAsUsername}
          onChange={(next) => onChange('useEmailAsUsername', next)}
        />
        <ToggleSetting
          label={t('organizations.advanced.useOrganizationIssuer')}
          checked={value.useOrganizationIssuer}
          onChange={(next) => onChange('useOrganizationIssuer', next)}
        />
        <ToggleSetting
          label={t('organizations.advanced.usePermanentAvatar')}
          checked={value.usePermanentAvatar}
          onChange={(next) => onChange('usePermanentAvatar', next)}
        />
        <ToggleSetting
          label={t('organizations.advanced.enableSoftDeletion')}
          checked={value.enableSoftDeletion}
          onChange={(next) => onChange('enableSoftDeletion', next)}
        />
        <ToggleSetting
          label={t('organizations.advanced.hasPrivilegeConsent')}
          checked={value.hasPrivilegeConsent}
          onChange={(next) => onChange('hasPrivilegeConsent', next)}
        />
      </SettingsSection>

      <SettingsSection title={t('organizations.advanced.networkTitle')}>
        <TextSetting
          label={t('organizations.advanced.ipWhitelist')}
          value={value.ipWhitelist}
          onChange={(next) => onChange('ipWhitelist', next)}
        />
        <TextSetting
          label={t('organizations.advanced.trustedDbHosts')}
          value={value.trustedDbHosts}
          onChange={(next) => onChange('trustedDbHosts', next)}
        />
      </SettingsSection>

      <SettingsSection title={t('organizations.advanced.retentionTitle')}>
        <NumberSetting
          label={t('organizations.advanced.initScore')}
          value={value.initScore}
          onChange={(next) => onChange('initScore', next)}
        />
        <NumberSetting
          label={t('organizations.advanced.recordRetentionDays')}
          value={value.recordRetentionDays}
          onChange={(next) => onChange('recordRetentionDays', next)}
        />
        <NumberSetting
          label={t('organizations.advanced.tokenRetentionDays')}
          value={value.tokenRetentionDays}
          onChange={(next) => onChange('tokenRetentionDays', next)}
        />
      </SettingsSection>

      <SettingsSection title={t('organizations.advanced.integrationTitle')}>
        <SelectSetting
          label={t('organizations.advanced.accountMenu')}
          value={value.accountMenu}
          options={accountMenuOptions}
          onChange={(next) => onChange('accountMenu', next)}
        />
        <TagsSetting
          label={t('organizations.advanced.ldapAttributes')}
          value={value.ldapAttributes}
          placeholder={t('organizations.advanced.ldapAttributePlaceholder')}
          onChange={(next) => onChange('ldapAttributes', next)}
        />
        <ToggleSetting
          label={t('organizations.advanced.enableLdapPassword')}
          checked={value.enableLdapPassword}
          onChange={(next) => onChange('enableLdapPassword', next)}
        />
        <ToggleSetting
          label={t('organizations.advanced.enableRadius')}
          checked={value.enableRadius}
          onChange={(next) => onChange('enableRadius', next)}
        />
        <ToggleSetting
          label={t('organizations.advanced.disableRadiusMfa')}
          checked={value.disableRadiusMfa}
          onChange={(next) => onChange('disableRadiusMfa', next)}
        />
        <SelectSetting
          label={t('organizations.advanced.dcrPolicy')}
          value={value.dcrPolicy}
          options={dcrPolicyOptions}
          onChange={(next) => onChange('dcrPolicy', next)}
        />
      </SettingsSection>
    </div>
  );
}
