import type { OrganizationView } from '@brainid/api-client';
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

type OrganizationDeleteDialogProps = {
  target: OrganizationView | null;
  deleting: boolean;
  onOpenChange(open: boolean): void;
  onConfirm(): void;
};

export function OrganizationDeleteDialog({
  target,
  deleting,
  onOpenChange,
  onConfirm
}: OrganizationDeleteDialogProps) {
  const { t } = useI18n();

  return (
    <AlertDialog open={target !== null} onOpenChange={onOpenChange}>
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{t('organizations.deleteDialog.title')}</AlertDialogTitle>
          <AlertDialogDescription>
            {t('organizations.deleteDialog.description', {
              name: target?.orgName ?? ''
            })}
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel disabled={deleting}>
            {t('organizations.deleteDialog.cancel')}
          </AlertDialogCancel>
          <AlertDialogAction
            className="bg-destructive text-white hover:bg-destructive/90"
            disabled={deleting}
            onClick={(event) => {
              event.preventDefault();
              onConfirm();
            }}
          >
            {deleting ? t('common.loading') : t('organizations.deleteDialog.confirm')}
          </AlertDialogAction>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
