import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { UserTagView } from '../../../../services/user-tags';

interface UserTagDeleteDialogProps {
  target: UserTagView | null;
  deleting: boolean;
  onOpenChange: (open: boolean) => void;
  onConfirm: () => Promise<void>;
}

export function UserTagDeleteDialog({
  target,
  deleting,
  onOpenChange,
  onConfirm
}: UserTagDeleteDialogProps) {
  const { t } = useI18n();

  return (
    <AlertDialog open={Boolean(target)} onOpenChange={onOpenChange}>
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{t('tags.deleteDialog.title')}</AlertDialogTitle>
          <AlertDialogDescription>
            {t('tags.deleteDialog.description', { name: target?.name ?? '' })}
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel disabled={deleting}>{t('tags.deleteDialog.cancel')}</AlertDialogCancel>
          <AlertDialogAction
            disabled={deleting}
            onClick={(event) => {
              event.preventDefault();
              void onConfirm();
            }}
          >
            {t('tags.deleteDialog.confirm')}
          </AlertDialogAction>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
