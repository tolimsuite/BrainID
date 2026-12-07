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

type MigrationCancelDialogProps = {
  open: boolean;
  jobName: string;
  cancelling: boolean;
  onOpenChange(open: boolean): void;
  onConfirm(): void;
};

export function MigrationCancelDialog({
  open,
  jobName,
  cancelling,
  onOpenChange,
  onConfirm
}: MigrationCancelDialogProps) {
  const { t } = useI18n();

  return (
    <AlertDialog open={open} onOpenChange={onOpenChange}>
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{t('migrations.cancelDialog.title')}</AlertDialogTitle>
          <AlertDialogDescription>
            {t('migrations.cancelDialog.description', { name: jobName })}
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel disabled={cancelling}>
            {t('migrations.cancelDialog.cancel')}
          </AlertDialogCancel>
          <AlertDialogAction
            disabled={cancelling}
            onClick={(event) => {
              event.preventDefault();
              onConfirm();
            }}
          >
            {t('migrations.cancelDialog.confirm')}
          </AlertDialogAction>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
