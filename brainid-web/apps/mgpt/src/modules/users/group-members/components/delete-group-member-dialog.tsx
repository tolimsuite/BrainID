import type { GroupMemberView } from '@brainid/api-client';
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
import { memberName } from '../model';

interface DeleteGroupMemberDialogProps {
  target: GroupMemberView | null;
  deleting: boolean;
  onConfirm: () => void;
  onClose: () => void;
}

export function DeleteGroupMemberDialog({
  target,
  deleting,
  onConfirm,
  onClose
}: DeleteGroupMemberDialogProps) {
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
          <AlertDialogTitle>{t('groupMembers.deleteDialog.title')}</AlertDialogTitle>
          <AlertDialogDescription>
            {t('groupMembers.deleteDialog.description', {
              name: target ? memberName(target) : ''
            })}
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel disabled={deleting}>
            {t('groupMembers.deleteDialog.cancel')}
          </AlertDialogCancel>
          <AlertDialogAction
            disabled={deleting}
            onClick={(event) => {
              event.preventDefault();
              onConfirm();
            }}
          >
            {t('groupMembers.deleteDialog.confirm')}
          </AlertDialogAction>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
