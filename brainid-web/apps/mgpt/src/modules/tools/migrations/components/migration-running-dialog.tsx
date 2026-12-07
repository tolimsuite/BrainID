import {
  AlertDialog,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogHeader,
  AlertDialogTitle
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';

type MigrationRunningDialogProps = {
  open: boolean;
};

export function MigrationRunningDialog({ open }: MigrationRunningDialogProps) {
  const { t } = useI18n();

  return (
    <AlertDialog open={open} onOpenChange={() => undefined}>
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{t('migrations.runningTitle')}</AlertDialogTitle>
          <AlertDialogDescription>{t('migrations.runningDescription')}</AlertDialogDescription>
        </AlertDialogHeader>
      </AlertDialogContent>
    </AlertDialog>
  );
}
