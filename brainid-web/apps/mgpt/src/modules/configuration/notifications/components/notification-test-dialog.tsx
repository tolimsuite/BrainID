import type { FormEvent } from 'react';

import {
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
  Input
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { NotificationTemplate } from '../../../../services/notifications';

interface NotificationTestDialogProps {
  target: NotificationTemplate | null;
  recipient: string;
  variables: string;
  testing: boolean;
  onRecipientChange: (value: string) => void;
  onVariablesChange: (value: string) => void;
  onSubmit: (event: FormEvent<HTMLFormElement>) => void;
  onClose: () => void;
}

export function NotificationTestDialog({
  target,
  recipient,
  variables,
  testing,
  onRecipientChange,
  onVariablesChange,
  onSubmit,
  onClose
}: NotificationTestDialogProps) {
  const { t } = useI18n();

  return (
    <Dialog open={Boolean(target)} onOpenChange={(open) => !testing && !open && onClose()}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{t('notifications.testTitle')}</DialogTitle>
          <DialogDescription>{target?.code}</DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit}>
          <FieldGroup className="grid gap-4">
            <Field>
              <FieldLabel htmlFor="notification-recipient">
                {t('notifications.templates.form.recipient')}
              </FieldLabel>
              <Input
                id="notification-recipient"
                value={recipient}
                onChange={(event) => onRecipientChange(event.target.value)}
                required
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="notification-variables">
                {t('notifications.templates.form.variables')}
              </FieldLabel>
              <Input
                id="notification-variables"
                value={variables}
                onChange={(event) => onVariablesChange(event.target.value)}
                placeholder='{"name":"Alice"}'
              />
            </Field>
          </FieldGroup>
          <DialogFooter className="mt-6">
            <Button type="button" variant="outline" disabled={testing} onClick={onClose}>
              {t('common.cancel')}
            </Button>
            <Button type="submit" disabled={testing}>
              {testing ? t('common.saving') : t('common.save')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
