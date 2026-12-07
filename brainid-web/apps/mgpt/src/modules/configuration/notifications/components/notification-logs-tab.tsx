import { StatusBadge } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import { fetchNotificationLogs, type NotificationLog } from '../../../../services/notifications';
import { formatDate } from '../../../../utils/date';

export function NotificationLogsTab() {
  const { t, locale } = useI18n();

  return (
    <CrudPage<NotificationLog>
      embedded
      idPrefix="notification-logs"
      title={t('notifications.logs.title')}
      description={t('notifications.logs.description')}
      columns={[
        {
          key: 'channel',
          label: t('notifications.logs.columns.channel'),
          render: (row) => <StatusBadge tone="info">{row.channel}</StatusBadge>
        },
        { key: 'recipient', label: t('notifications.logs.columns.recipient') },
        { key: 'templateCode', label: t('notifications.logs.columns.template') },
        {
          key: 'status',
          label: t('common.status'),
          render: (row) => (
            <StatusBadge tone={row.status === 'SENT' ? 'success' : 'danger'}>
              {row.status}
            </StatusBadge>
          )
        },
        {
          key: 'error',
          label: t('notifications.logs.columns.error'),
          render: (row) => row.error || '—'
        },
        {
          key: 'createdDate',
          label: t('common.createdDate'),
          render: (row) => formatDate(row.createdDate, locale)
        }
      ]}
      fetchPage={(page, size) => fetchNotificationLogs(page, size)}
      rowKey={(row) => row.id}
    />
  );
}
