import type { ResourceView } from '@brainid/api-client';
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

type PermissionDeleteDialogProps = {
  target: ResourceView | null;
  pending: boolean;
  onCancel(): void;
  onConfirm(): void;
};

export function PermissionDeleteDialog({
  target,
  pending,
  onCancel,
  onConfirm
}: PermissionDeleteDialogProps) {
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
          <AlertDialogTitle>{t('permissions.deleteDialog.title')}</AlertDialogTitle>
          <AlertDialogDescription>
            {t('permissions.deleteDialog.description', {
              name: target?.resourceName ?? ''
            })}
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel disabled={pending}>
            {t('permissions.deleteDialog.cancel')}
          </AlertDialogCancel>
          <AlertDialogAction
            disabled={pending}
            onClick={(event) => {
              event.preventDefault();
              onConfirm();
            }}
          >
            {t('permissions.deleteDialog.confirm')}
          </AlertDialogAction>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
