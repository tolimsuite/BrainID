import { useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { describeError } from '../../../utils/errors';
import { ucApi } from '../../../utils/uc-api';

export function usePrivacyExport() {
  const { t } = useI18n();
  const [exporting, setExporting] = useState(false);

  async function exportData() {
    if (exporting) {
      return;
    }
    setExporting(true);
    try {
      const data = await ucApi.privacyExport();
      const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' });
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `brainid-privacy-export-${new Date().toISOString().slice(0, 10)}.json`;
      document.body.append(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
      toast.success(t('privacy.exported'), { id: 'privacy-export' });
    } catch (error) {
      toast.error(describeError(error, t('privacy.exportFailed')), { id: 'privacy-export' });
    } finally {
      setExporting(false);
    }
  }

  return { exporting, exportData };
}
