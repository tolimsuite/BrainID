import { useState, type FormEvent } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { createCsvMigrationJob, createJdbcMigrationJob } from '../../../../services/migrations';
import { describeError } from '../../../../utils/errors';
import {
  emptyCreateForm,
  validateCreateForm,
  type CreateFormState,
  type SourceType
} from '../model';

export function useMigrationCreate(reload: () => void) {
  const { t } = useI18n();
  const [open, setOpen] = useState(false);
  const [sourceType, setSourceType] = useState<SourceType>('CSV');
  const [form, setForm] = useState<CreateFormState>(() => emptyCreateForm());
  const [creating, setCreating] = useState(false);

  function setField<K extends keyof CreateFormState>(key: K, value: CreateFormState[K]) {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function openCreate() {
    setForm(emptyCreateForm());
    setSourceType('CSV');
    setOpen(true);
  }

  function handleOpenChange(next: boolean) {
    if (!creating) {
      setOpen(next);
    }
  }

  function close() {
    setOpen(false);
  }

  async function handleCreate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (creating) {
      return;
    }
    const invalid = validateCreateForm(form, sourceType, t);
    if (invalid) {
      toast.error(invalid, { id: 'migration-form' });
      return;
    }

    setCreating(true);
    try {
      if (sourceType === 'CSV' && form.csvFile) {
        await createCsvMigrationJob({
          name: form.name.trim(),
          mapping: form.mapping,
          file: form.csvFile,
          dryRun: form.dryRun
        });
      } else {
        await createJdbcMigrationJob({
          name: form.name.trim(),
          url: form.jdbcUrl.trim(),
          driverClass: form.jdbcDriver.trim(),
          username: form.jdbcUsername.trim(),
          query: form.jdbcQuery.trim() || undefined,
          table: form.jdbcTable.trim() || undefined,
          mapping: form.mapping,
          dryRun: form.dryRun
        });
      }
      toast.success(t('migrations.created'), { id: 'migration-create' });
      setOpen(false);
      reload();
    } catch (error) {
      toast.error(describeError(error, t('migrations.createFailed')), {
        id: 'migration-create'
      });
    } finally {
      setCreating(false);
    }
  }

  return {
    open,
    sourceType,
    setSourceType,
    form,
    creating,
    setField,
    openCreate,
    handleOpenChange,
    close,
    handleCreate
  };
}
