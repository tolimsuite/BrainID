import { useState } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { testSiemTarget, type SiemTargetView } from '../../../../services/siem';
import { describeError } from '../../../../utils/errors';

export function useSiemTestDialog() {
  const { t } = useI18n();
  const [testTarget, setTestTarget] = useState<SiemTargetView | null>(null);
  const [testing, setTesting] = useState(false);

  function openTest(target: SiemTargetView) {
    setTestTarget(target);
  }

  function closeTest() {
    setTestTarget(null);
  }

  async function confirmTest() {
    if (!testTarget || testing) {
      return;
    }
    setTesting(true);
    try {
      const result = await testSiemTarget(testTarget.id);
      if (result.delivered) {
        toast.success(t('siem.test.delivered'), {
          id: 'siem-test',
          description: t('siem.test.deliveredDescription', { name: testTarget.name })
        });
      } else {
        toast.error(t('siem.test.undelivered'), {
          id: 'siem-test',
          description: result.error || t('siem.test.undeliveredDescription'),
          duration: 8000
        });
      }
      setTestTarget(null);
    } catch (error) {
      toast.error(describeError(error, t('siem.test.failed')), { id: 'siem-test' });
    } finally {
      setTesting(false);
    }
  }

  return {
    testTarget,
    testing,
    openTest,
    closeTest,
    confirmTest
  };
}
