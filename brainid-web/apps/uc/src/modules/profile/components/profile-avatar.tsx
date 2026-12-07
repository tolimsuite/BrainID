import { useState } from 'react';

import { Button } from '@brainid/share-ui';
import { Trash2Icon } from 'lucide-react';

import { ConfirmDialog } from '../../../components/confirm-dialog';
import { useI18n } from '../../../i18n';

type ProfileAvatarProps = {
  picture: string | null;
  initial: string;
  uploading: boolean;
  removing: boolean;
  onUpload: (file: File) => Promise<void>;
  onRemove: () => Promise<void>;
};

export function ProfileAvatar({
  picture,
  initial,
  uploading,
  removing,
  onUpload,
  onRemove
}: ProfileAvatarProps) {
  const { t } = useI18n();
  const [confirmOpen, setConfirmOpen] = useState(false);

  return (
    <div className="flex items-center gap-4">
      {picture ? (
        <img
          src={picture}
          alt={t('profile.avatar')}
          className="size-16 rounded-full border border-border object-cover"
        />
      ) : (
        <span className="grid size-16 place-items-center rounded-full bg-muted text-lg font-medium text-muted-foreground">
          {initial}
        </span>
      )}
      <div className="space-y-1">
        <label className="block cursor-pointer text-sm text-brand underline-offset-4 hover:underline">
          <span role="status" aria-live="polite">
            {uploading ? t('profile.uploading') : t('profile.changeAvatar')}
          </span>
          <input
            type="file"
            accept="image/png,image/jpeg,image/webp"
            className="sr-only"
            aria-label={t('profile.changeAvatar')}
            disabled={removing}
            onChange={(event) => {
              const file = event.target.files?.[0];
              if (file) {
                void onUpload(file);
              }
              event.target.value = '';
            }}
          />
        </label>
        {picture ? (
          <Button
            type="button"
            variant="ghost"
            size="sm"
            disabled={removing || uploading}
            onClick={() => setConfirmOpen(true)}
          >
            <Trash2Icon aria-hidden />
            {t('profile.avatarRemove')}
          </Button>
        ) : null}
      </div>
      <ConfirmDialog
        open={confirmOpen}
        title={t('profile.avatarRemove')}
        description={t('profile.avatarRemoveConfirm')}
        confirmLabel={t('profile.avatarRemove')}
        cancelLabel={t('common.cancel')}
        destructive
        onConfirm={() => {
          setConfirmOpen(false);
          void onRemove();
        }}
        onOpenChange={setConfirmOpen}
      />
    </div>
  );
}
