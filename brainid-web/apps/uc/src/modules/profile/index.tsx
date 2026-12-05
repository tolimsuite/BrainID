import { useEffect, useMemo, useRef, useState, type FormEvent } from 'react';

import {
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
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
  Skeleton,
  toast
} from '@brainid/share-ui';

import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { isValidAvatarFile } from '../../utils/avatar';
import { describeError } from '../../utils/errors';
import { ucApi, type UcProfile } from '../../utils/uc-api';

type ProfileForm = {
  displayName: string;
  nickName: string;
  givenName: string;
  familyName: string;
  webSite: string;
  locale: string;
  timeZone: string;
  preferredLanguage: string;
};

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

const LANGUAGE_OPTIONS = ['zh-CN', 'en'];
const TIME_ZONE_OPTIONS = [
  'Asia/Shanghai',
  'Asia/Hong_Kong',
  'Asia/Tokyo',
  'UTC',
  'Europe/London',
  'America/New_York'
];
function toForm(data: UcProfile): ProfileForm {
  return {
    displayName: data.displayName ?? '',
    nickName: data.nickName ?? '',
    givenName: data.givenName ?? '',
    familyName: data.familyName ?? '',
    webSite: data.webSite ?? '',
    locale: data.locale ?? '',
    timeZone: data.timeZone ?? '',
    preferredLanguage: data.preferredLanguage ?? ''
  };
}

export function ProfilePage() {
  const { t } = useI18n();
  const tRef = useRef(t);
  tRef.current = t;
  const [profile, setProfile] = useState<UcProfile | null>(null);
  const [form, setForm] = useState<ProfileForm>(emptyForm);
  const [initialForm, setInitialForm] = useState<ProfileForm>(emptyForm);
  const [picture, setPicture] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [loading, setLoading] = useState(true);
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadNonce, setLoadNonce] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setLoadFailed(false);
    void (async () => {
      try {
        const data = await ucApi.profile();
        if (!active) {
          return;
        }
        const next = toForm(data);
        setProfile(data);
        setPicture(data.picture ?? null);
        setForm(next);
        setInitialForm(next);
      } catch (error) {
        if (active) {
          setLoadFailed(true);
          toast.error(describeError(error, tRef.current('profile.loadFailed')), {
            id: 'profile-load'
          });
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    })();
    return () => {
      active = false;
    };
  }, [loadNonce]);

  const dirty = useMemo(
    () => JSON.stringify(form) !== JSON.stringify(initialForm),
    [form, initialForm]
  );

  useEffect(() => {
    if (!dirty) {
      return;
    }
    const handleBeforeUnload = (event: BeforeUnloadEvent) => {
      event.preventDefault();
      event.returnValue = tRef.current('profile.unsaved');
    };
    window.addEventListener('beforeunload', handleBeforeUnload);
    return () => window.removeEventListener('beforeunload', handleBeforeUnload);
  }, [dirty]);

  function update(field: keyof ProfileForm, value: string) {
    setForm((current) => ({ ...current, [field]: value }));
  }

  async function uploadAvatar(file: File) {
    if (uploading) {
      return;
    }
    if (!isValidAvatarFile(file)) {
      toast.error(t('profile.avatarInvalid'), { id: 'profile-avatar' });
      return;
    }
    setUploading(true);
    try {
      const image = await new Promise<string>((resolve, reject) => {
        const reader = new FileReader();
        reader.onload = () => resolve(String(reader.result));
        reader.onerror = () => reject(reader.error);
        reader.readAsDataURL(file);
      });
      const updated = await ucApi.updateAvatar(image);
      setPicture(updated.picture ?? image);
      setProfile(updated);
      const next = toForm(updated);
      setForm(next);
      setInitialForm(next);
      toast.success(t('profile.avatarUpdated'), { id: 'profile-avatar' });
    } catch (error) {
      toast.error(describeError(error, t('profile.avatarFailed')), {
        id: 'profile-avatar'
      });
    } finally {
      setUploading(false);
    }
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
      const next = toForm(updated);
      setForm(next);
      setInitialForm(next);
      toast.success(t('profile.saved'), { id: 'profile-save' });
    } catch (error) {
      toast.error(describeError(error, t('profile.failed')), { id: 'profile-save' });
    } finally {
      setSaving(false);
    }
  }

  const timeZoneOptions = TIME_ZONE_OPTIONS.includes(form.timeZone)
    ? TIME_ZONE_OPTIONS
    : form.timeZone
      ? [form.timeZone, ...TIME_ZONE_OPTIONS]
      : TIME_ZONE_OPTIONS;

  return (
    <UcShell>
      <Card>
        <CardHeader>
          <h1 className="font-heading text-2xl font-semibold">{t('profile.title')}</h1>
          <CardDescription>{t('profile.description')}</CardDescription>
        </CardHeader>
        <CardContent>
          {loadFailed ? (
            <div
              role="alert"
              className="flex flex-col items-start gap-3 rounded-lg border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive sm:flex-row sm:items-center sm:justify-between"
            >
              <span>{t('profile.loadFailed')}</span>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => setLoadNonce((value) => value + 1)}
              >
                {t('common.retry')}
              </Button>
            </div>
          ) : loading || !profile ? (
            <div className="grid gap-4 sm:grid-cols-2">
              {Array.from({ length: 8 }).map((_, index) => (
                <div key={index} className="space-y-2">
                  <Skeleton className="h-4 w-24" />
                  <Skeleton className="h-8 w-full" />
                </div>
              ))}
            </div>
          ) : (
            <form onSubmit={submit} className="space-y-6" aria-busy={saving}>
              <div className="flex items-center gap-4">
                {picture ? (
                  <img
                    src={picture}
                    alt={t('profile.avatar')}
                    className="size-16 rounded-full border border-border object-cover"
                  />
                ) : (
                  <span className="grid size-16 place-items-center rounded-full bg-muted text-lg font-medium text-muted-foreground">
                    {(profile.displayName ?? profile.username ?? '?').slice(0, 1)}
                  </span>
                )}
                <label className="cursor-pointer text-sm text-brand underline-offset-4 hover:underline">
                  {uploading ? t('profile.uploading') : t('profile.changeAvatar')}
                  <input
                    type="file"
                    accept="image/png,image/jpeg,image/webp"
                    className="sr-only"
                    onChange={(event) => {
                      const file = event.target.files?.[0];
                      if (file) {
                        void uploadAvatar(file);
                      }
                      event.target.value = '';
                    }}
                  />
                </label>
              </div>
              <FieldGroup className="grid gap-4 sm:grid-cols-2">
                <Field>
                  <FieldLabel htmlFor="profile-username">{t('profile.username')}</FieldLabel>
                  <Input id="profile-username" value={profile.username} disabled />
                </Field>
                <Field>
                  <FieldLabel htmlFor="profile-email">{t('profile.email')}</FieldLabel>
                  <Input id="profile-email" value={profile.email ?? ''} disabled />
                  <FieldDescription>{t('profile.managedByAdmin')}</FieldDescription>
                </Field>
                <Field>
                  <FieldLabel htmlFor="profile-mobile">{t('profile.mobile')}</FieldLabel>
                  <Input id="profile-mobile" value={profile.mobile ?? ''} disabled />
                  <FieldDescription>{t('profile.managedByAdmin')}</FieldDescription>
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
                  <Select value={form.locale} onValueChange={(value) => value && update('locale', value)}>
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
                    onValueChange={(value) => value && update('timeZone', value)}
                  >
                    <SelectTrigger id="profile-timeZone" className="w-full">
                      <SelectValue placeholder="Asia/Shanghai" />
                    </SelectTrigger>
                    <SelectContent>
                      {timeZoneOptions.map((option) => (
                        <SelectItem key={option} value={option}>
                          {option}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </Field>
                <Field>
                  <FieldLabel htmlFor="profile-language">
                    {t('profile.preferredLanguage')}
                  </FieldLabel>
                  <Select
                    value={form.preferredLanguage}
                    onValueChange={(value) => value && update('preferredLanguage', value)}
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
              <div className="flex flex-wrap items-center gap-2">
                <Button type="submit" variant="brand" disabled={saving}>
                  {t('common.save')}
                </Button>
                <Button
                  type="button"
                  variant="outline"
                  disabled={!dirty || saving}
                  onClick={() => setForm(initialForm)}
                >
                  {t('profile.reset')}
                </Button>
              </div>
            </form>
          )}
        </CardContent>
      </Card>
    </UcShell>
  );
}