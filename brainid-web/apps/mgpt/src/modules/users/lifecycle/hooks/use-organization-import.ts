import { useState, type FormEvent } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { importOrganizations } from '../../../../services/identity-tools';
import { describeError } from '../../../../utils/errors';

export function useOrganizationImport() {
  const { t } = useI18n();
  const [file, setFile] = useState<File | null>(null);
  const [updateExist, setUpdateExist] = useState(false);
  const [importing, setImporting] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!file || importing) {
      return;
    }
    setImporting(true);
    try {
      await importOrganizations(file, updateExist);
      toast.success(t('identityTools.importDone'), { id: 'identity-import' });
      setFile(null);
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), { id: 'identity-import' });
    } finally {
      setImporting(false);
    }
  }

  return { file, setFile, updateExist, setUpdateExist, importing, submit };
}

export type OrganizationImportState = ReturnType<typeof useOrganizationImport>;
