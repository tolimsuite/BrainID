import {
  Field,
  FieldGroup,
  FieldLabel,
  Input,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue
} from '@brainid/share-ui';

import { brandInputClass } from '../../../components/form-styles';
import { useI18n } from '../../../i18n';
import type { UcProfile } from '../../../utils/uc-api';
import { LANGUAGE_OPTIONS, timeZoneOptions, type ProfileFormValues } from '../model';

type ProfileFieldsProps = {
  profile: UcProfile;
  form: ProfileFormValues;
  onChange: (field: keyof ProfileFormValues, value: string) => void;
};

export function ProfileFields({ profile, form, onChange }: ProfileFieldsProps) {
  const { t } = useI18n();
  const zones = timeZoneOptions(form.timeZone);

  return (
    <FieldGroup className="grid gap-4 sm:grid-cols-2">
      <Field>
        <FieldLabel htmlFor="profile-username">{t('profile.username')}</FieldLabel>
        <Input id="profile-username" value={profile.username} disabled />
      </Field>
      <Field>
        <FieldLabel htmlFor="profile-displayName">{t('profile.displayName')}</FieldLabel>
        <Input
          id="profile-displayName"
          className={brandInputClass}
          value={form.displayName}
          onChange={(event) => onChange('displayName', event.target.value)}
        />
      </Field>
      <Field>
        <FieldLabel htmlFor="profile-nickName">{t('profile.nickName')}</FieldLabel>
        <Input
          id="profile-nickName"
          className={brandInputClass}
          value={form.nickName}
          onChange={(event) => onChange('nickName', event.target.value)}
        />
      </Field>
      <Field>
        <FieldLabel htmlFor="profile-givenName">{t('profile.givenName')}</FieldLabel>
        <Input
          id="profile-givenName"
          className={brandInputClass}
          value={form.givenName}
          onChange={(event) => onChange('givenName', event.target.value)}
        />
      </Field>
      <Field>
        <FieldLabel htmlFor="profile-familyName">{t('profile.familyName')}</FieldLabel>
        <Input
          id="profile-familyName"
          className={brandInputClass}
          value={form.familyName}
          onChange={(event) => onChange('familyName', event.target.value)}
        />
      </Field>
      <Field>
        <FieldLabel htmlFor="profile-webSite">{t('profile.webSite')}</FieldLabel>
        <Input
          id="profile-webSite"
          className={brandInputClass}
          value={form.webSite}
          onChange={(event) => onChange('webSite', event.target.value)}
        />
      </Field>
      <Field>
        <FieldLabel htmlFor="profile-locale">{t('profile.locale')}</FieldLabel>
        <Select value={form.locale} onValueChange={(value) => value && onChange('locale', value)}>
          <SelectTrigger id="profile-locale" className="w-full">
            <SelectValue placeholder="zh-CN" />
          </SelectTrigger>
          <SelectContent>
            {LANGUAGE_OPTIONS.map((option) => (
              <SelectItem key={option} value={option}>
                {option}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </Field>
      <Field>
        <FieldLabel htmlFor="profile-timeZone">{t('profile.timeZone')}</FieldLabel>
        <Select
          value={form.timeZone}
          onValueChange={(value) => value && onChange('timeZone', value)}
        >
          <SelectTrigger id="profile-timeZone" className="w-full">
            <SelectValue placeholder="Asia/Shanghai" />
          </SelectTrigger>
          <SelectContent>
            {zones.map((option) => (
              <SelectItem key={option} value={option}>
                {option}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </Field>
      <Field>
        <FieldLabel htmlFor="profile-language">{t('profile.preferredLanguage')}</FieldLabel>
        <Select
          value={form.preferredLanguage}
          onValueChange={(value) => value && onChange('preferredLanguage', value)}
        >
          <SelectTrigger id="profile-language" className="w-full">
            <SelectValue placeholder="zh-CN" />
          </SelectTrigger>
          <SelectContent>
            {LANGUAGE_OPTIONS.map((option) => (
              <SelectItem key={option} value={option}>
                {option}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </Field>
    </FieldGroup>
  );
}
