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
import type { SessionPolicyView } from '../../../../services/session-policies';

interface DeleteSessionPolicyDialogProps {
  target: SessionPolicyView | null;
  deleting: boolean;
  onConfirm: () => void;
  onClose: () => void;
}

export function DeleteSessionPolicyDialog({
  target,
  deleting,
  onConfirm,
  onClose
}: DeleteSessionPolicyDialogProps) {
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
          <AlertDialogTitle>{t('sessionPolicies.deleteDialog.title')}</AlertDialogTitle>
          <AlertDialogDescription>
            {t('sessionPolicies.deleteDialog.description')}
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel disabled={deleting}>
            {t('sessionPolicies.deleteDialog.cancel')}
          </AlertDialogCancel>
          <AlertDialogAction
            disabled={deleting}
            onClick={(event) => {
              event.preventDefault();
              onConfirm();
            }}
          >
            {t('sessionPolicies.deleteDialog.confirm')}
          </AlertDialogAction>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
