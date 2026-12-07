import type { UserView } from '@brainid/api-client';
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

type BulkDeleteUsersDialogProps = {
  open: boolean;
  count: number;
  pending: boolean;
  onOpenChange(open: boolean): void;
  onConfirm(): void;
};

export function BulkDeleteUsersDialog({
  open,
  count,
  pending,
  onOpenChange,
  onConfirm
}: BulkDeleteUsersDialogProps) {
  const { t } = useI18n();

  return (
    <AlertDialog open={open} onOpenChange={onOpenChange}>
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{t('users.bulkDeleteDialog.title')}</AlertDialogTitle>
          <AlertDialogDescription>
            {t('users.bulkDeleteDialog.description', { count })}
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel disabled={pending}>
            {t('users.bulkDeleteDialog.cancel')}
          </AlertDialogCancel>
          <AlertDialogAction
            disabled={pending}
            onClick={(event) => {
              event.preventDefault();
              onConfirm();
            }}
          >
            {t('users.bulkDeleteDialog.confirm')}
          </AlertDialogAction>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}

type DeleteUserDialogProps = {
  target: UserView | null;
  pending: boolean;
  onCancel(): void;
  onConfirm(): void;
};

export function DeleteUserDialog({ target, pending, onCancel, onConfirm }: DeleteUserDialogProps) {
  const { t } = useI18n();

  return (
    <AlertDialog
      open={Boolean(target)}
      onOpenChange={(open) => {
        if (!open && !pending) {
          onCancel();
        }
      }}
    >
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{t('users.deleteDialog.title')}</AlertDialogTitle>
          <AlertDialogDescription>
            {t('users.deleteDialog.description', {
              name: target?.displayName || target?.username || ''
            })}
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel disabled={pending}>{t('users.deleteDialog.cancel')}</AlertDialogCancel>
          <AlertDialogAction
            disabled={pending}
            onClick={(event) => {
              event.preventDefault();
              onConfirm();
            }}
          >
            {t('users.deleteDialog.confirm')}
          </AlertDialogAction>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
