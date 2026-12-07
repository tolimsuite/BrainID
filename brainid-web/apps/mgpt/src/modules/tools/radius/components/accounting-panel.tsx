import { StatusBadge } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import { fetchRadiusAccounting, type RadiusAccounting } from '../../../../services/radius';
import { formatDate } from '../../../../utils/date';
import { formatBytes } from '../model';

export function AccountingPanel() {
  const { t, locale } = useI18n();

  return (
    <CrudPage<RadiusAccounting>
      embedded
      idPrefix="radius-accounting"
      title={t('radius.accounting.title')}
      description={t('radius.accounting.description')}
      columns={[
        { key: 'sessionId', label: t('radius.accounting.columns.sessionId') },
        { key: 'username', label: t('radius.accounting.columns.username') },
        { key: 'nasIp', label: t('radius.accounting.columns.nasIp') },
        {
          key: 'status',
          label: t('common.status'),
          render: (row) => <StatusBadge tone="info">{row.status}</StatusBadge>
        },
        {
          key: 'inputOctets',
          label: t('radius.accounting.columns.input'),
          render: (row) => formatBytes(row.inputOctets)
        },
        {
          key: 'outputOctets',
          label: t('radius.accounting.columns.output'),
          render: (row) => formatBytes(row.outputOctets)
        },
        {
          key: 'sessionTime',
          label: t('radius.accounting.columns.sessionTime'),
          render: (row) => `${row.sessionTime}s`
        },
        {
          key: 'eventTime',
          label: t('radius.accounting.columns.eventTime'),
          render: (row) => formatDate(row.eventTime, locale)
        }
      ]}
      fetchPage={(page, size) => fetchRadiusAccounting(page, size)}
      rowKey={(row) => row.id}
    />
  );
}
