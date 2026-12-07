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

type SiemTestDialogProps = {
  target: SiemTargetView | null;
  testing: boolean;
  onClose(): void;
  onConfirm(): void;
};

export function SiemTestDialog({ target, testing, onClose, onConfirm }: SiemTestDialogProps) {
  const { t } = useI18n();

  return (
    <AlertDialog
      open={Boolean(target)}
      onOpenChange={(open) => {
        if (!open && !testing) {
          onClose();
        }
      }}
    >
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{t('siem.test.title')}</AlertDialogTitle>
          <AlertDialogDescription>
            {t('siem.test.description', { name: target?.name ?? '' })}
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel disabled={testing}>{t('siem.test.cancel')}</AlertDialogCancel>
          <AlertDialogAction
            disabled={testing}
            onClick={(event) => {
              event.preventDefault();
              onConfirm();
            }}
          >
            {testing ? t('siem.test.sending') : t('siem.test.confirm')}
          </AlertDialogAction>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
