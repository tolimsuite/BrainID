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

import type { SiemTargetView } from '../../../../services/siem';
import { useI18n } from '../../../../i18n';

type SiemDeleteDialogProps = {
  target: SiemTargetView | null;
  deleting: boolean;
  onClose(): void;
  onConfirm(): void;
};

export function SiemDeleteDialog({ target, deleting, onClose, onConfirm }: SiemDeleteDialogProps) {
  const { t } = useI18n();

  return (
    <AlertDialog
      open={Boolean(target)}
      onOpenChange={(open) => {
        if (!open && !deleting) {
          onClose();
        }
      }}
    >
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{t('siem.deleteDialog.title')}</AlertDialogTitle>
          <AlertDialogDescription>
            {t('siem.deleteDialog.description', { name: target?.name ?? '' })}
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel disabled={deleting}>{t('siem.deleteDialog.cancel')}</AlertDialogCancel>
          <AlertDialogAction
            disabled={deleting}
            onClick={(event) => {
              event.preventDefault();
              onConfirm();
            }}
          >
            {t('siem.deleteDialog.confirm')}
          </AlertDialogAction>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
