import { useI18n } from '../../../../i18n';
import type { SecurityPolicy } from '../model';
import {
  NumberSetting,
  SettingsSection,
  TagsSetting,
  TextSetting,
  ToggleSetting
} from './organization-settings';

type OrganizationSecurityTabProps = {
  value: SecurityPolicy;
  onChange<K extends keyof SecurityPolicy>(key: K, value: SecurityPolicy[K]): void;
};

export function OrganizationSecurityTab({ value, onChange }: OrganizationSecurityTabProps) {
  const { t } = useI18n();

  return (
    <div className="space-y-6">
      <SettingsSection title={t('organizations.security.sessionsTitle')}>
        <NumberSetting
          label={t('organizations.security.inactiveTimeoutMinutes')}
          value={value.inactiveTimeoutMinutes}
          onChange={(next) => onChange('inactiveTimeoutMinutes', next)}
        />
        <NumberSetting
          label={t('organizations.security.disableInactiveUserDays')}
          value={value.disableInactiveUserDays}
          onChange={(next) => onChange('disableInactiveUserDays', next)}
        />
      </SettingsSection>

      <SettingsSection title={t('organizations.security.stuffingTitle')}>
        <NumberSetting
          label={t('organizations.security.stuffingFailureThreshold')}
          value={value.stuffingFailureThreshold}
          onChange={(next) => onChange('stuffingFailureThreshold', next)}
        />
        <NumberSetting
          label={t('organizations.security.stuffingBlockMinutes')}
          value={value.stuffingBlockMinutes}
          onChange={(next) => onChange('stuffingBlockMinutes', next)}
        />
      </SettingsSection>

      <SettingsSection title={t('organizations.security.alertsTitle')}>
        <ToggleSetting
          label={t('organizations.security.alertOnNewLocation')}
          checked={value.alertOnNewLocation}
          onChange={(next) => onChange('alertOnNewLocation', next)}
        />
        <ToggleSetting
          label={t('organizations.security.alertOnNewDevice')}
          checked={value.alertOnNewDevice}
          onChange={(next) => onChange('alertOnNewDevice', next)}
        />
        <TagsSetting
          label={t('organizations.security.alertEmails')}
          value={value.alertEmails}
          placeholder={t('organizations.security.alertEmailPlaceholder')}
          onChange={(next) => onChange('alertEmails', next)}
          wide
        />
      </SettingsSection>

      <SettingsSection
        title={t('organizations.security.adaptiveRiskTitle')}
        description={t('organizations.security.adaptiveRiskDescription')}
      >
        <ToggleSetting
          label={t('organizations.security.adaptiveRisk')}
          checked={value.adaptiveRisk}
          onChange={(next) => onChange('adaptiveRisk', next)}
          wide
        />
        {value.adaptiveRisk ? (
          <>
            <NumberSetting
              label={t('organizations.security.riskMfaScore')}
              value={value.riskMfaScore}
              max={100}
              onChange={(next) => onChange('riskMfaScore', next)}
            />
            <NumberSetting
              label={t('organizations.security.riskDenyScore')}
              value={value.riskDenyScore}
              max={100}
              onChange={(next) => onChange('riskDenyScore', next)}
            />
            <NumberSetting
              label={t('organizations.security.impossibleTravelHours')}
              value={value.impossibleTravelHours}
              onChange={(next) => onChange('impossibleTravelHours', next)}
            />
            <TextSetting
              label={t('organizations.security.riskCountryHeader')}
              value={value.riskCountryHeader}
              placeholder="CF-IPCountry"
              onChange={(next) => onChange('riskCountryHeader', next)}
            />
            <TagsSetting
              label={t('organizations.security.riskTrustedNetworks')}
              value={value.riskTrustedNetworks}
              placeholder="10.0.0.0/8"
              onChange={(next) => onChange('riskTrustedNetworks', next)}
            />
            <TagsSetting
              label={t('organizations.security.riskBlockedCountries')}
              value={value.riskBlockedCountries}
              placeholder="KP"
              onChange={(next) => onChange('riskBlockedCountries', next)}
            />
          </>
        ) : null}
      </SettingsSection>

      <SettingsSection title={t('organizations.security.privacyTitle')}>
        <ToggleSetting
          label={t('organizations.security.maskSensitiveData')}
          checked={value.maskSensitiveData}
          onChange={(next) => onChange('maskSensitiveData', next)}
        />
        <ToggleSetting
          label={t('organizations.security.allowDataExport')}
          checked={value.allowDataExport}
          onChange={(next) => onChange('allowDataExport', next)}
        />
        <ToggleSetting
          label={t('organizations.security.allowAccountDeletion')}
          checked={value.allowAccountDeletion}
          onChange={(next) => onChange('allowAccountDeletion', next)}
        />
      </SettingsSection>

      <SettingsSection title={t('organizations.security.smsTitle')}>
        <ToggleSetting
          label={t('organizations.security.smsDomesticOnly')}
          checked={value.smsDomesticOnly}
          onChange={(next) => onChange('smsDomesticOnly', next)}
          wide
        />
        <NumberSetting
          label={t('organizations.security.smsPerPhoneHourly')}
          value={value.smsPerPhoneHourly}
          onChange={(next) => onChange('smsPerPhoneHourly', next)}
        />
        <NumberSetting
          label={t('organizations.security.smsPerPhoneDaily')}
          value={value.smsPerPhoneDaily}
          onChange={(next) => onChange('smsPerPhoneDaily', next)}
        />
        <NumberSetting
          label={t('organizations.security.smsPerPrefixHourly')}
          value={value.smsPerPrefixHourly}
          onChange={(next) => onChange('smsPerPrefixHourly', next)}
        />
        <NumberSetting
          label={t('organizations.security.smsDailyAlertCount')}
          value={value.smsDailyAlertCount}
          onChange={(next) => onChange('smsDailyAlertCount', next)}
        />
        <NumberSetting
          label={t('organizations.security.smsDailyLimit')}
          value={value.smsDailyLimit}
          onChange={(next) => onChange('smsDailyLimit', next)}
        />
      </SettingsSection>

      <SettingsSection title={t('organizations.security.migrationTitle')}>
        <TextSetting
          label={t('organizations.security.passwordMigrationPlugin')}
          value={value.passwordMigrationPlugin}
          onChange={(next) => onChange('passwordMigrationPlugin', next)}
        />
        <TextSetting
          label={t('organizations.security.passwordMigrationUrl')}
          type="url"
          value={value.passwordMigrationUrl}
          placeholder="https://example.authing.cn"
          onChange={(next) => onChange('passwordMigrationUrl', next)}
        />
        <TextSetting
          label={t('organizations.security.passwordMigrationSecret')}
          type="password"
          value={value.passwordMigrationSecret}
          onChange={(next) => onChange('passwordMigrationSecret', next)}
          wide
        />
      </SettingsSection>

      <SettingsSection title={t('organizations.security.certificatesTitle')}>
        <NumberSetting
          label={t('organizations.security.certExpireAlertDays')}
          value={value.certExpireAlertDays}
          onChange={(next) => onChange('certExpireAlertDays', next)}
        />
        <ToggleSetting
          label={t('organizations.security.autoRotateCerts')}
          checked={value.autoRotateCerts}
          onChange={(next) => onChange('autoRotateCerts', next)}
        />
        <ToggleSetting
          label={t('organizations.security.recordMcpToolCalls')}
          checked={value.recordMcpToolCalls}
          onChange={(next) => onChange('recordMcpToolCalls', next)}
        />
      </SettingsSection>
    </div>
  );
}
