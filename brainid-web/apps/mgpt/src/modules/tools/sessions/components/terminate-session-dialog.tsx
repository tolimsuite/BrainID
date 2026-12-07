import type { HistoryLoginView } from '@brainid/api-client';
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

interface TerminateSessionDialogProps {
  target: HistoryLoginView | null;
  terminating: boolean;
  onConfirm: () => void;
  onClose: () => void;
}

export function TerminateSessionDialog({
  target,
  terminating,
  onConfirm,
  onClose
}: TerminateSessionDialogProps) {
  const { t } = useI18n();

  return (
    <AlertDialog
      open={Boolean(target)}
      onOpenChange={(open) => {
        if (!open && !terminating) {
          onClose();
        }
      }}
    >
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{t('sessions.terminateDialog.title')}</AlertDialogTitle>
          <AlertDialogDescription>
            {t('sessions.terminateDialog.description', {
              user: target?.displayName || target?.username || target?.userId || ''
            })}
          </AlertDialogDescription>
          <p className="text-xs text-muted-foreground">{t('sessions.terminateDialog.hint')}</p>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel disabled={terminating}>
            {t('sessions.terminateDialog.cancel')}
          </AlertDialogCancel>
          <AlertDialogAction
            disabled={terminating}
            onClick={(event) => {
              event.preventDefault();
              onConfirm();
            }}
          >
            {t('sessions.terminateDialog.confirm')}
          </AlertDialogAction>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
