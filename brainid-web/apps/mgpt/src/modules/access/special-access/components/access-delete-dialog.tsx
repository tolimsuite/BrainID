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
import type { AccessRow } from '../model';

type AccessDeleteDialogProps = {
  target: AccessRow | null;
  onClose(): void;
  onConfirm(): void;
};

export function AccessDeleteDialog({ target, onClose, onConfirm }: AccessDeleteDialogProps) {
  const { t } = useI18n();

  return (
    <AlertDialog
      open={target !== null}
      onOpenChange={(open) => {
        if (!open) {
          onClose();
        }
      }}
    >
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{t('accessControl.deleteDialog.title')}</AlertDialogTitle>
          <AlertDialogDescription>
            {t('accessControl.deleteDialog.description', {
              app: target?.appName ?? target?.appId ?? ''
            })}
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel>{t('accessControl.deleteDialog.cancel')}</AlertDialogCancel>
          <AlertDialogAction onClick={onConfirm}>
            {t('accessControl.deleteDialog.confirm')}
          </AlertDialogAction>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
