import type { SocialProvider } from '@brainid/api-client';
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

type SocialServiceDeleteDialogProps = {
  target: SocialProvider | null;
  deleting: boolean;
  onOpenChange(open: boolean): void;
  onConfirm(): void;
};

export function SocialServiceDeleteDialog({
  target,
  deleting,
  onOpenChange,
  onConfirm
}: SocialServiceDeleteDialogProps) {
  const { t } = useI18n();

  return (
    <AlertDialog open={Boolean(target)} onOpenChange={onOpenChange}>
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{t('socialServices.deleteDialog.title')}</AlertDialogTitle>
          <AlertDialogDescription>
            {t('socialServices.deleteDialog.description', {
              name: target?.providerName ?? ''
            })}
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel disabled={deleting}>
            {t('socialServices.deleteDialog.cancel')}
          </AlertDialogCancel>
          <AlertDialogAction
            disabled={deleting}
            onClick={(event) => {
              event.preventDefault();
              onConfirm();
            }}
          >
            {t('socialServices.deleteDialog.confirm')}
          </AlertDialogAction>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
