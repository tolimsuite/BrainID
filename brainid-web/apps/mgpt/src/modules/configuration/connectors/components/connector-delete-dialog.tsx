import type { Connector } from '@brainid/api-client';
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

type ConnectorDeleteDialogProps = {
  target: Connector | null;
  pending: boolean;
  onCancel(): void;
  onConfirm(): void;
};

export function ConnectorDeleteDialog({
  target,
  pending,
  onCancel,
  onConfirm
}: ConnectorDeleteDialogProps) {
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
          <AlertDialogTitle>{t('connectors.deleteDialog.title')}</AlertDialogTitle>
          <AlertDialogDescription>
            {t('connectors.deleteDialog.description', {
              name: target?.connName ?? ''
            })}
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel disabled={pending}>
            {t('connectors.deleteDialog.cancel')}
          </AlertDialogCancel>
          <AlertDialogAction
            disabled={pending}
            onClick={(event) => {
              event.preventDefault();
              onConfirm();
            }}
          >
            {t('connectors.deleteDialog.confirm')}
          </AlertDialogAction>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
