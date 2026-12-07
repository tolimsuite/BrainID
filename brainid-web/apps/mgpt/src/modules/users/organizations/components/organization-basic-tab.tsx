import { useMemo } from 'react';

import type { TreeNodeView } from '@brainid/api-client';
import {
  Field,
  FieldLabel,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  buildParentItems,
  ORGANIZATION_TYPE_OPTIONS,
  ROOT_PARENT_VALUE,
  STATUS_ACTIVE,
  STATUS_DISABLED,
  type BasicProfile,
  type OrganizationEditorForm
} from '../model';
import {
  SelectSetting,
  SettingsSection,
  TagsSetting,
  TextareaSetting,
  TextSetting,
  ToggleSetting
} from './organization-settings';

type OrganizationBasicTabProps = {
  form: OrganizationEditorForm;
  treeNodes: TreeNodeView[];
  onFieldChange<K extends keyof OrganizationEditorForm>(
    key: K,
    value: OrganizationEditorForm[K]
  ): void;
  onProfileChange<K extends keyof BasicProfile>(key: K, value: BasicProfile[K]): void;
};

export function OrganizationBasicTab({
  form,
  treeNodes,
  onFieldChange,
  onProfileChange
}: OrganizationBasicTabProps) {
  const { t } = useI18n();
  const parentItems = useMemo(
    () => buildParentItems(treeNodes, form.id, t),
    [form.id, t, treeNodes]
  );
  const statusItems = useMemo(
    () => [
      { value: String(STATUS_ACTIVE), label: t('organizations.status.active') },
      { value: String(STATUS_DISABLED), label: t('organizations.status.disabled') }
    ],
    [t]
  );
  const typeItems = useMemo(() => {
    const options = ORGANIZATION_TYPE_OPTIONS.map((option) => ({
      value: option.value,
      label: t(option.labelKey)
    }));
    if (form.type && !options.some((option) => option.value === form.type)) {
      options.push({ value: form.type, label: form.type });
    }
    return options;
  }, [form.type, t]);
  const profile = form.basicProfile;

  return (
    <div className="space-y-6">
      <SettingsSection title={t('organizations.basic.identityTitle')}>
        <TextSetting
          label={t('organizations.form.code')}
          value={form.orgCode}
          onChange={(value) => onFieldChange('orgCode', value)}
        />
        <TextSetting
          label={t('organizations.form.name')}
          value={form.orgName}
          onChange={(value) => onFieldChange('orgName', value)}
        />
        <TextSetting
          label={t('organizations.form.fullName')}
          value={form.fullName}
          onChange={(value) => onFieldChange('fullName', value)}
        />
        <Field>
          <FieldLabel>{t('organizations.form.parent')}</FieldLabel>
          <Select
            value={form.parentId || ROOT_PARENT_VALUE}
            onValueChange={(value) =>
              onFieldChange('parentId', value === ROOT_PARENT_VALUE ? '' : String(value))
            }
            items={parentItems}
          >
            <SelectTrigger className="w-full">
              <SelectValue placeholder={t('organizations.form.rootOption')} />
            </SelectTrigger>
            <SelectContent>
              {parentItems.map((item) => (
                <SelectItem
                  key={item.value}
                  value={item.value}
                  style={{ paddingLeft: `${0.375 + item.depth * 1.25}rem` }}
                >
                  {item.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </Field>
        <SelectSetting
          label={t('organizations.form.type')}
          value={form.type}
          options={typeItems}
          onChange={(value) => onFieldChange('type', value)}
        />
        <TextSetting
          label={t('organizations.form.sort')}
          value={form.sortIndex}
          onChange={(value) => onFieldChange('sortIndex', value)}
        />
        <Field>
          <FieldLabel>{t('organizations.form.status')}</FieldLabel>
          <Select
            value={form.status}
            onValueChange={(value) => onFieldChange('status', String(value))}
            items={statusItems}
          >
            <SelectTrigger className="w-full">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value={String(STATUS_ACTIVE)}>
                {t('organizations.status.active')}
              </SelectItem>
              <SelectItem value={String(STATUS_DISABLED)}>
                {t('organizations.status.disabled')}
              </SelectItem>
            </SelectContent>
          </Select>
        </Field>
        <TextareaSetting
          label={t('organizations.form.note')}
          value={form.description}
          onChange={(value) => onFieldChange('description', value)}
          wide
        />
      </SettingsSection>

      <SettingsSection title={t('organizations.basic.contactTitle')}>
        <TextSetting
          label={t('organizations.basic.contact')}
          value={form.contact}
          onChange={(value) => onFieldChange('contact', value)}
        />
        <TextSetting
          label={t('organizations.basic.email')}
          type="email"
          value={form.email}
          onChange={(value) => onFieldChange('email', value)}
        />
        <TextSetting
          label={t('organizations.basic.phone')}
          value={form.phone}
          onChange={(value) => onFieldChange('phone', value)}
        />
        <TextSetting
          label={t('organizations.basic.fax')}
          value={form.fax}
          onChange={(value) => onFieldChange('fax', value)}
        />
        <TextSetting
          label={t('organizations.basic.postalCode')}
          value={form.postalCode}
          onChange={(value) => onFieldChange('postalCode', value)}
        />
        <TextSetting
          label={t('organizations.basic.country')}
          value={form.country}
          onChange={(value) => onFieldChange('country', value)}
        />
        <TextSetting
          label={t('organizations.basic.region')}
          value={form.region}
          onChange={(value) => onFieldChange('region', value)}
        />
        <TextSetting
          label={t('organizations.basic.locality')}
          value={form.locality}
          onChange={(value) => onFieldChange('locality', value)}
        />
        <TextSetting
          label={t('organizations.basic.street')}
          value={form.street}
          onChange={(value) => onFieldChange('street', value)}
        />
        <TextareaSetting
          label={t('organizations.basic.address')}
          value={form.address}
          onChange={(value) => onFieldChange('address', value)}
          wide
        />
      </SettingsSection>

      <SettingsSection
        title={t('organizations.basic.brandingTitle')}
        description={t('organizations.basic.brandingDescription')}
      >
        <TextSetting
          label={t('organizations.basic.logo')}
          type="url"
          value={profile.logo}
          onChange={(value) => onProfileChange('logo', value)}
        />
        <TextSetting
          label={t('organizations.basic.favicon')}
          type="url"
          value={profile.favicon}
          onChange={(value) => onProfileChange('favicon', value)}
        />
        <TextSetting
          label={t('organizations.basic.websiteUrl')}
          type="url"
          value={profile.websiteUrl}
          onChange={(value) => onProfileChange('websiteUrl', value)}
        />
        <TextSetting
          label={t('organizations.basic.defaultAvatar')}
          type="url"
          value={profile.defaultAvatar}
          onChange={(value) => onProfileChange('defaultAvatar', value)}
        />
        <ToggleSetting
          label={t('organizations.basic.enableDarkLogo')}
          checked={profile.enableDarkLogo}
          onChange={(checked) => onProfileChange('enableDarkLogo', checked)}
        />
        {profile.enableDarkLogo ? (
          <TextSetting
            label={t('organizations.basic.logoDark')}
            type="url"
            value={profile.logoDark}
            onChange={(value) => onProfileChange('logoDark', value)}
          />
        ) : null}
      </SettingsSection>

      <SettingsSection title={t('organizations.basic.preferencesTitle')}>
        <TagsSetting
          label={t('organizations.basic.languages')}
          value={profile.languages}
          placeholder={t('organizations.basic.languagePlaceholder')}
          onChange={(value) => onProfileChange('languages', value)}
        />
        <TagsSetting
          label={t('organizations.basic.countryCodes')}
          value={profile.countryCodes}
          placeholder={t('organizations.basic.countryCodePlaceholder')}
          onChange={(value) => onProfileChange('countryCodes', value)}
        />
        <TagsSetting
          label={t('organizations.basic.userTypes')}
          value={profile.userTypes}
          placeholder={t('organizations.basic.userTypePlaceholder')}
          onChange={(value) => onProfileChange('userTypes', value)}
        />
        <TagsSetting
          label={t('organizations.basic.tags')}
          value={profile.tags}
          onChange={(value) => onProfileChange('tags', value)}
        />
        <TagsSetting
          label={t('organizations.basic.blockedEmailDomains')}
          value={profile.blockedEmailDomains}
          placeholder={t('organizations.basic.blockedEmailDomainPlaceholder')}
          onChange={(value) => onProfileChange('blockedEmailDomains', value)}
          wide
        />
        <ToggleSetting
          label={t('organizations.basic.blockDisposableEmails')}
          checked={profile.blockDisposableEmails}
          onChange={(checked) => onProfileChange('blockDisposableEmails', checked)}
        />
        <ToggleSetting
          label={t('organizations.basic.enableTour')}
          checked={profile.enableTour}
          onChange={(checked) => onProfileChange('enableTour', checked)}
        />
        <ToggleSetting
          label={t('organizations.basic.disableSignin')}
          checked={profile.disableSignin}
          onChange={(checked) => onProfileChange('disableSignin', checked)}
        />
        <ToggleSetting
          label={t('organizations.basic.disableConsole')}
          checked={profile.disableConsole}
          onChange={(checked) => onProfileChange('disableConsole', checked)}
        />
      </SettingsSection>
    </div>
  );
}
