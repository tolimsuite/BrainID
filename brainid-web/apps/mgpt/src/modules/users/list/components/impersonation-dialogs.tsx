import type { FormEvent } from 'react';

import type { UserView } from '@brainid/api-client';
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  Button,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Field,
  FieldGroup,
  FieldLabel,
  Input,
  Textarea
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';

type ImpersonateUserDialogProps = {
  open: boolean;
  target: UserView | null;
  reason: string;
  ttl: string;
  pending: boolean;
  onReasonChange(value: string): void;
  onTtlChange(value: string): void;
  onSubmit(event: FormEvent<HTMLFormElement>): void;
  onCancel(): void;
  onOpenChange(open: boolean): void;
};

export function ImpersonateUserDialog({
  open,
  target,
  reason,
  ttl,
  pending,
  onReasonChange,
  onTtlChange,
  onSubmit,
  onCancel,
  onOpenChange
}: ImpersonateUserDialogProps) {
  const { t } = useI18n();

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-md">
        <DialogHeader>
          <DialogTitle>{t('users.impersonation.title')}</DialogTitle>
          <DialogDescription>
            {t('users.impersonation.description', {
              name: target?.displayName || target?.username || ''
            })}
          </DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit}>
          <FieldGroup>
            <Field>
              <FieldLabel htmlFor="user-impersonation-reason">
                {t('users.impersonation.reason')}
              </FieldLabel>
              <Textarea
                id="user-impersonation-reason"
                value={reason}
                maxLength={500}
                placeholder={t('users.impersonation.reasonPlaceholder')}
                onChange={(event) => onReasonChange(event.target.value)}
                required
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="user-impersonation-ttl">
                {t('users.impersonation.ttl')}
              </FieldLabel>
              <Input
                id="user-impersonation-ttl"
                type="number"
                inputMode="numeric"
                min={10}
                max={300}
                value={ttl}
                onChange={(event) => onTtlChange(event.target.value)}
              />
              <p className="text-xs text-muted-foreground">{t('users.impersonation.ttlHint')}</p>
            </Field>
            <p className="text-xs text-warning">{t('users.impersonation.warning')}</p>
          </FieldGroup>
          <DialogFooter className="mt-6">
            <Button type="button" variant="outline" disabled={pending} onClick={onCancel}>
              {t('users.impersonation.cancel')}
            </Button>
            <Button type="submit" disabled={pending}>
              {t('users.impersonation.continue')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}

type ImpersonationConfirmDialogProps = {
  open: boolean;
  target: UserView | null;
  reason: string;
  pending: boolean;
  onOpenChange(open: boolean): void;
  onConfirm(): void;
};

export function ImpersonationConfirmDialog({
  open,
  target,
  reason,
  pending,
  onOpenChange,
  onConfirm
}: ImpersonationConfirmDialogProps) {
  const { t } = useI18n();

  return (
    <AlertDialog open={open} onOpenChange={onOpenChange}>
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>{t('users.impersonation.confirmTitle')}</AlertDialogTitle>
          <AlertDialogDescription>
            {t('users.impersonation.confirmDescription', {
              name: target?.displayName || target?.username || '',
              reason: reason.trim()
            })}
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel disabled={pending}>
            {t('users.impersonation.cancel')}
          </AlertDialogCancel>
          <AlertDialogAction
            disabled={pending}
            onClick={(event) => {
              event.preventDefault();
              onConfirm();
            }}
          >
            {pending ? t('users.impersonation.issuing') : t('users.impersonation.confirm')}
          </AlertDialogAction>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  );
}
