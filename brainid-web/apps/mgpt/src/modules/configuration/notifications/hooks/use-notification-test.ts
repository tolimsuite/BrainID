import { useState, type FormEvent } from 'react';

import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  testNotificationTemplate,
  type NotificationTemplate
} from '../../../../services/notifications';
import { describeError } from '../../../../utils/errors';
import { parseNotificationVariables } from '../model';

export function useNotificationTest() {
  const { t } = useI18n();
  const [testTarget, setTestTarget] = useState<NotificationTemplate | null>(null);
  const [recipient, setRecipient] = useState('');
  const [variables, setVariables] = useState('{}');
  const [testing, setTesting] = useState(false);

  function openTest(target: NotificationTemplate) {
    setTestTarget(target);
    setRecipient('');
    setVariables('{}');
  }

  function closeTest() {
    setTestTarget(null);
  }

  async function submitTest(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!testTarget || testing) {
      return;
    }
    setTesting(true);
    try {
      const parsed = parseNotificationVariables(variables);
      const log = await testNotificationTemplate(testTarget.id, recipient.trim(), parsed);
      toast.success(t('notifications.testDone', { status: log.status }), {
        id: 'notification-test'
      });
      setTestTarget(null);
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), {
        id: 'notification-test'
      });
    } finally {
      setTesting(false);
    }
  }

  return {
    testTarget,
    recipient,
    variables,
    testing,
    openTest,
    closeTest,
    submitTest,
    setRecipient,
    setVariables
  };
}
