import type { Synchronizer } from '@brainid/api-client';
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

type RunSynchronizerDialogProps = {
  target: Synchronizer | null;
  pending: boolean;
  onDismiss(): void;
  onConfirm(): void;
};

export function RunSynchronizerDialog({
  target,
  pending,
  onDismiss,
  onConfirm
}: RunSynchronizerDialogProps) {
  const { t } = useI18n();

  return (
    <AlertDialog
      open={Boolean(target)}
      onOpenChange={(open) => {
        if (!open && !pending) {
          onDismiss();
        }
      }}
    >
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{t('synchronizers.runDialog.title')}</AlertDialogTitle>
          <AlertDialogDescription>
            {t('synchronizers.runDialog.description', {
              name: target?.name ?? ''
            })}
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel disabled={pending}>
            {t('synchronizers.runDialog.cancel')}
          </AlertDialogCancel>
          <AlertDialogAction
            disabled={pending}
            onClick={(event) => {
              event.preventDefault();
              onConfirm();
            }}
          >
            {pending ? t('synchronizers.runDialog.running') : t('synchronizers.runDialog.confirm')}
          </AlertDialogAction>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}

type DeleteSynchronizerDialogProps = {
  target: Synchronizer | null;
  pending: boolean;
  onDismiss(): void;
  onConfirm(): void;
};

export function DeleteSynchronizerDialog({
  target,
  pending,
  onDismiss,
  onConfirm
}: DeleteSynchronizerDialogProps) {
  const { t } = useI18n();

  return (
    <AlertDialog
      open={Boolean(target)}
      onOpenChange={(open) => {
        if (!open && !pending) {
          onDismiss();
        }
      }}
    >
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{t('synchronizers.deleteDialog.title')}</AlertDialogTitle>
          <AlertDialogDescription>
            {t('synchronizers.deleteDialog.description', {
              name: target?.name ?? ''
            })}
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel disabled={pending}>
            {t('synchronizers.deleteDialog.cancel')}
          </AlertDialogCancel>
          <AlertDialogAction
            disabled={pending}
            onClick={(event) => {
              event.preventDefault();
              onConfirm();
            }}
          >
            {t('synchronizers.deleteDialog.confirm')}
          </AlertDialogAction>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
