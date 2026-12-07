import { useState, type FormEvent } from 'react';

import {
  Button,
  Checkbox,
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
  toast
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { importUsers } from '../../../../services/users';
import { describeError } from '../../../../utils/errors';

type UserImportDialogProps = {
  open: boolean;
  onOpenChange(open: boolean): void;
  onImported(): void;
};

export function UserImportDialog({ open, onOpenChange, onImported }: UserImportDialogProps) {
  const { t } = useI18n();
  const [importFile, setImportFile] = useState<File | null>(null);
  const [updateExist, setUpdateExist] = useState(false);
  const [importing, setImporting] = useState(false);

  function handleOpenChange(next: boolean) {
    if (importing) {
      return;
    }
    onOpenChange(next);
    if (!next) {
      setImportFile(null);
      setUpdateExist(false);
    }
  }

  async function handleImport(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (importing) {
      return;
    }
    if (!importFile) {
      toast.error(t('users.batchAddDialog.fileRequired'), { id: 'users-import' });
      return;
    }
    setImporting(true);
    try {
      await importUsers(importFile, updateExist);
      toast.success(t('users.batchAddDialog.success'), { id: 'users-import' });
      onOpenChange(false);
      setImportFile(null);
      setUpdateExist(false);
      onImported();
    } catch (error) {
      toast.error(describeError(error, t('users.batchAddDialog.failed')), {
        id: 'users-import'
      });
    } finally {
      setImporting(false);
    }
  }

  return (
    <Dialog open={open} onOpenChange={handleOpenChange}>
      <DialogContent className="sm:max-w-lg">
        <DialogHeader>
          <DialogTitle>{t('users.batchAddDialog.title')}</DialogTitle>
          <DialogDescription>{t('users.batchAddDialog.description')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={handleImport}>
          <FieldGroup>
            <Field>
              <FieldLabel htmlFor="user-import-file">{t('users.batchAddDialog.file')}</FieldLabel>
              <Input
                id="user-import-file"
                type="file"
                accept=".xlsx,.xls"
                onChange={(event) => setImportFile(event.target.files?.[0] ?? null)}
              />
              <p className="text-xs text-muted-foreground">{t('users.batchAddDialog.fileHint')}</p>
            </Field>
            <Field orientation="horizontal" className="items-center">
              <Checkbox
                id="user-import-update"
                checked={updateExist}
                onCheckedChange={(value) => setUpdateExist(value === true)}
              />
              <FieldLabel htmlFor="user-import-update">
                {t('users.batchAddDialog.updateExist')}
              </FieldLabel>
            </Field>
          </FieldGroup>
          <DialogFooter className="mt-6">
            <Button
              type="button"
              variant="outline"
              disabled={importing}
              onClick={() => onOpenChange(false)}
            >
              {t('users.form.cancel')}
            </Button>
            <Button type="submit" disabled={importing}>
              {importing ? t('users.form.saving') : t('users.batchAddDialog.submit')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
