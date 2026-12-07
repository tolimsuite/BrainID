import { useEffect, useState } from 'react';

import { Card, Skeleton, StatusBadge } from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import {
  fetchLoginRisks,
  fetchRiskSummary,
  type LoginRisk,
  type RiskSummary
} from '../../../../services/risk';
import { formatDate } from '../../../../utils/date';

export function RiskSummaryPanel() {
  const { t, locale } = useI18n();
  const [summary, setSummary] = useState<RiskSummary | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    fetchRiskSummary()
      .then((value) => {
        if (active) {
          setSummary(value);
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, []);

  return (
    <div className="space-y-4">
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        {loading ? (
          Array.from({ length: 4 }).map((_, index) => (
            <Skeleton key={`risk-summary-${index}`} className="h-24" />
          ))
        ) : (
          <>
            <Card className="p-4">
              <p className="text-xs text-muted-foreground">{t('risk.summary.window')}</p>
              <p className="mt-2 text-2xl font-semibold">
                {summary?.days ?? 0} {t('risk.summary.days')}
              </p>
            </Card>
            <Card className="p-4">
              <p className="text-xs text-muted-foreground">{t('risk.summary.total')}</p>
              <p className="mt-2 text-2xl font-semibold">{summary?.total ?? 0}</p>
            </Card>
            {(Array.isArray(summary?.levels) ? summary.levels : []).map((level) => (
              <Card key={level.level} className="p-4">
                <p className="text-xs text-muted-foreground">{level.level}</p>
                <p className="mt-2 text-2xl font-semibold">{level.count}</p>
              </Card>
            ))}
          </>
        )}
      </div>

      <Card className="p-4">
        <p className="text-sm font-medium">{t('risk.summary.topFactors')}</p>
        {Array.isArray(summary?.topFactors) && summary.topFactors.length ? (
          <div className="mt-3 flex flex-wrap gap-2">
            {summary.topFactors.map((factor) => (
              <span
                key={factor.factor}
                className="rounded-md border border-border bg-muted/40 px-2 py-1 text-xs"
              >
                {factor.factor} · {factor.count}
              </span>
            ))}
          </div>
        ) : (
          <p className="mt-3 text-xs text-muted-foreground">{t('common.empty')}</p>
        )}
      </Card>

      <CrudPage<LoginRisk>
        embedded
        idPrefix="login-risk"
        title={t('risk.summary.historyTitle')}
        description={t('risk.summary.historyDescription')}
        columns={[
          {
            key: 'username',
            label: t('risk.summary.columns.username'),
            render: (row) => row.username || row.userId || '—'
          },
          { key: 'ip', label: t('risk.summary.columns.ip') },
          {
            key: 'score',
            label: t('risk.summary.columns.score'),
            render: (row) => String(row.score)
          },
          {
            key: 'level',
            label: t('risk.summary.columns.level'),
            render: (row) => (
              <StatusBadge
                tone={row.level === 'HIGH' ? 'danger' : row.level === 'MEDIUM' ? 'warning' : 'info'}
              >
                {row.level}
              </StatusBadge>
            )
          },
          {
            key: 'factors',
            label: t('risk.summary.columns.factors'),
            render: (row) => (row.factors?.length ? row.factors.join(', ') : '—')
          },
          {
            key: 'createdDate',
            label: t('risk.summary.columns.createdDate'),
            render: (row) => formatDate(row.createdDate, locale)
          }
        ]}
        fetchPage={(page, size) => fetchLoginRisks(page, size)}
        rowKey={(row) => row.id}
      />
    </div>
  );
}
