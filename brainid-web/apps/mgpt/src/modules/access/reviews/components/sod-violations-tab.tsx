import { StatusBadge } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import { fetchSodViolations, type SodViolation } from '../../../../services/governance';

export function SodViolationsTab() {
  const { t } = useI18n();

  return (
    <CrudPage<SodViolation>
      embedded
      idPrefix="sod-violations"
      title={t('governance.sodViolations.title')}
      description={t('governance.sodViolations.description')}
      columns={[
        { key: 'ruleName', label: t('governance.sodViolations.columns.rule') },
        {
          key: 'severity',
          label: t('governance.sodRules.columns.severity'),
          render: (row) => <StatusBadge tone="danger">{row.severity}</StatusBadge>
        },
        {
          key: 'username',
          label: t('governance.sodViolations.columns.user'),
          render: (row) => row.displayName || row.username || row.userId
        },
        { key: 'roleA', label: t('governance.sodRules.columns.roleA') },
        { key: 'roleB', label: t('governance.sodRules.columns.roleB') }
      ]}
      fetchPage={(page, size) => fetchSodViolations(page, size)}
      rowKey={(row) => `${row.ruleId}-${row.userId}`}
    />
  );
}
