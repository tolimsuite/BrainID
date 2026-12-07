import type { FormEvent } from 'react';

import { Button } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import type { UcProfile } from '../../../utils/uc-api';
import { avatarInitial, type ProfileFormValues } from '../model';
import { ProfileAvatar } from './profile-avatar';
import { ProfileFields } from './profile-fields';

type ProfileFormProps = {
  profile: UcProfile;
  form: ProfileFormValues;
  picture: string | null;
  dirty: boolean;
  saving: boolean;
  uploading: boolean;
  removingAvatar: boolean;
  onChange: (field: keyof ProfileFormValues, value: string) => void;
  onUpload: (file: File) => Promise<void>;
  onRemoveAvatar: () => Promise<void>;
  onReset: () => void;
  onSubmit: (event: FormEvent<HTMLFormElement>) => void;
};

export function ProfileForm({
  profile,
  form,
  picture,
  dirty,
  saving,
  uploading,
  removingAvatar,
  onChange,
  onUpload,
  onRemoveAvatar,
  onReset,
  onSubmit
}: ProfileFormProps) {
  const { t } = useI18n();

  return (
    <form onSubmit={onSubmit} className="space-y-6" aria-busy={saving}>
      <ProfileAvatar
        picture={picture}
        initial={avatarInitial(profile)}
        uploading={uploading}
        removing={removingAvatar}
        onUpload={onUpload}
        onRemove={onRemoveAvatar}
      />
      <ProfileFields profile={profile} form={form} onChange={onChange} />
      <div className="flex flex-wrap items-center gap-2">
        <Button type="submit" variant="brand" disabled={saving}>
          {t('common.save')}
        </Button>
        <Button type="button" variant="outline" disabled={!dirty || saving} onClick={onReset}>
          {t('profile.reset')}
        </Button>
      </div>
    </form>
  );
}
