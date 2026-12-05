import { useEffect, useState, type FormEvent } from 'react';

import {
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
  Field,
  FieldGroup,
  FieldLabel,
  Input,
  Skeleton,
  toast
} from '@brainid/share-ui';

import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { describeError } from '../../utils/errors';
import { ucApi, type UcProfile } from '../../utils/uc-api';

type ProfileForm = Omit<UcProfile, 'username'>;

const emptyForm: ProfileForm = {
  displayName: '',
  nickName: '',
  givenName: '',
  familyName: '',
  webSite: '',
  locale: '',
  timeZone: '',
  preferredLanguage: ''
};

export function ProfilePage() {
  const { t } = useI18n();
  const [profile, setProfile] = useState<UcProfile | null>(null);
  const [form, setForm] = useState<ProfileForm>(emptyForm);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    void (async () => {
      try {
        const data = await ucApi.profile();
        setProfile(data);
        setForm({
          displayName: data.displayName ?? '',
          nickName: data.nickName ?? '',
          givenName: data.givenName ?? '',
          familyName: data.familyName ?? '',
          webSite: data.webSite ?? '',
          locale: data.locale ?? '',
          timeZone: data.timeZone ?? '',
          preferredLanguage: data.preferredLanguage ?? ''
        });
      } catch (error) {
        toast.error(describeError(error, t('profile.failed')), { id: 'profile-load' });
      }
    })();
  }, [t]);

  function update(field: keyof ProfileForm, value: string) {
    setForm((current) => ({ ...current, [field]: value }));
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving) {
      return;
    }
    setSaving(true);
    try {
      const updated = await ucApi.updateProfile(form);
      setProfile(updated);
      toast.success(t('profile.saved'), { id: 'profile-save' });
    } catch (error) {
      toast.error(describeError(error, t('profile.failed')), { id: 'profile-save' });
    } finally {
      setSaving(false);
    }
  }

  return (
    <UcShell>
      <Card>
        <CardHeader>
          <CardTitle>{t('profile.title')}</CardTitle>
          <CardDescription>{t('profile.description')}</CardDescription>
        </CardHeader>
        <CardContent>
          {!profile ? (
            <div className="space-y-3">
              <Skeleton className="h-9 w-full" />
              <Skeleton className="h-9 w-full" />
              <Skeleton className="h-9 w-full" />
            </div>
          ) : (
            <form onSubmit={submit} className="space-y-6">
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field>
                  <FieldLabel htmlFor="profile-username">Username</FieldLabel>
                  <Input id="profile-username" value={profile.username} disabled />
                </Field>
                <Field>
                  <FieldLabel htmlFor="profile-displayName">
                    {t('profile.displayName')}
                  </FieldLabel>
                  <Input
                    id="profile-displayName"
                    value={form.displayName}
                    onChange={(event) => update('displayName', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="profile-nickName">{t('profile.nickName')}</FieldLabel>
                  <Input
                    id="profile-nickName"
                    value={form.nickName}
                    onChange={(event) => update('nickName', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="profile-givenName">{t('profile.givenName')}</FieldLabel>
                  <Input
                    id="profile-givenName"
                    value={form.givenName}
                    onChange={(event) => update('givenName', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="profile-familyName">{t('profile.familyName')}</FieldLabel>
                  <Input
                    id="profile-familyName"
                    value={form.familyName}
                    onChange={(event) => update('familyName', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="profile-webSite">{t('profile.webSite')}</FieldLabel>
                  <Input
                    id="profile-webSite"
                    value={form.webSite}
                    onChange={(event) => update('webSite', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="profile-locale">{t('profile.locale')}</FieldLabel>
                  <Input
                    id="profile-locale"
                    value={form.locale}
                    placeholder="zh-CN"
                    onChange={(event) => update('locale', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="profile-timeZone">{t('profile.timeZone')}</FieldLabel>
                  <Input
                    id="profile-timeZone"
                    value={form.timeZone}
                    placeholder="Asia/Shanghai"
                    onChange={(event) => update('timeZone', event.target.value)}
                  />
                </Field>
                <Field>
                  <FieldLabel htmlFor="profile-language">
                    {t('profile.preferredLanguage')}
                  </FieldLabel>
                  <Input
                    id="profile-language"
                    value={form.preferredLanguage}
                    placeholder="zh-CN"
                    onChange={(event) => update('preferredLanguage', event.target.value)}
                  />
                </Field>
              </FieldGroup>
              <Button type="submit" disabled={saving}>
                {t('common.save')}
              </Button>
            </form>
          )}
        </CardContent>
      </Card>
    </UcShell>
  );
}