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
import type { RunMode } from '../model';

type MigrationRunDialogProps = {
  open: boolean;
  mode: RunMode;
  jobName: string;
  password: string;
  running: boolean;
  onOpenChange(open: boolean): void;
  onPasswordChange(value: string): void;
  onSubmit(event: FormEvent<HTMLFormElement>): void;
  onCancel(): void;
};

export function MigrationRunDialog({
  open,
  mode,
  jobName,
  password,
  running,
  onOpenChange,
  onPasswordChange,
  onSubmit,
  onCancel
}: MigrationRunDialogProps) {
  const { t } = useI18n();

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-md">
        <DialogHeader>
          <DialogTitle>
            {mode === 'start' ? t('migrations.run.startTitle') : t('migrations.run.retryTitle')}
          </DialogTitle>
          <DialogDescription>
            {t('migrations.run.description', { name: jobName })}
          </DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit}>
          <FieldGroup>
            <Field>
              <FieldLabel htmlFor="migration-run-password">
                {t('migrations.run.password')}
              </FieldLabel>
              <Input
                id="migration-run-password"
                type="password"
                autoComplete="off"
                value={password}
                onChange={(event) => onPasswordChange(event.target.value)}
                required
              />
              <p className="text-xs text-muted-foreground">{t('migrations.run.passwordHint')}</p>
            </Field>
          </FieldGroup>
          <DialogFooter className="mt-6">
            <Button type="button" variant="outline" disabled={running} onClick={onCancel}>
              {t('migrations.run.cancel')}
            </Button>
            <Button type="submit" disabled={running}>
              {running
                ? t('migrations.run.running')
                : mode === 'start'
                  ? t('migrations.actions.start')
                  : t('migrations.actions.retry')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
