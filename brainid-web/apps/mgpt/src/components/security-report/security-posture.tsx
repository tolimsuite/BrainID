import { CheckCircle2Icon, ShieldAlertIcon } from 'lucide-react';

import { Card, StatusBadge } from '@brainid/share-ui';

import { useI18n } from '../../i18n';
import type { SecurityReport } from '../../services/security-dashboard';

function scoreReport(report: SecurityReport | null): number {
  const mfa = report?.mfaAdoption?.percentage ?? 0;
  const high = report?.riskyLogins?.high ?? 0;
  const medium = report?.riskyLogins?.medium ?? 0;
  const failed = (report?.failedLoginsByReason ?? []).reduce(
    (total, entry) => total + entry.count,
    0
  );
  const riskPenalty = Math.min(100, high * 20 + medium * 5 + failed * 0.5);
  return Math.round(mfa * 0.6 + Math.max(0, 100 - riskPenalty) * 0.4);
}

function ScoreRing({ score }: { score: number }) {
  const radius = 52;
  const circumference = 2 * Math.PI * radius;
  const offset = circumference * (1 - Math.min(Math.max(score, 0), 100) / 100);
  const tone = score >= 85 ? 'text-success' : score >= 65 ? 'text-warning' : 'text-destructive';

  return (
    <div className="relative size-[124px] shrink-0">
      <svg viewBox="0 0 124 124" className="size-full -rotate-90">
        <circle cx="62" cy="62" r={radius} className="fill-none stroke-muted" strokeWidth="9" />
        <circle
          cx="62"
          cy="62"
          r={radius}
          className={`fill-none transition-[stroke-dashoffset] duration-700 ${tone}`}
          stroke="currentColor"
          strokeWidth="9"
          strokeLinecap="round"
          strokeDasharray={circumference}
          strokeDashoffset={offset}
        />
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center">
        <span className="text-3xl font-bold tabular-nums">{score}</span>
        <span className="text-[11px] text-muted-foreground">/ 100</span>
      </div>
    </div>
  );
}

export function SecurityPosturePanel({ report }: { report: SecurityReport | null }) {
  const { t } = useI18n();
  const score = scoreReport(report);
  const mfaPercentage = report?.mfaAdoption?.percentage ?? 0;
  const high = report?.riskyLogins?.high ?? 0;
  const medium = report?.riskyLogins?.medium ?? 0;
  const low = report?.riskyLogins?.low ?? 0;
  const failed = (report?.failedLoginsByReason ?? []).reduce(
    (total, entry) => total + entry.count,
    0
  );

  const checks = [
    {
      key: 'mfa',
      ok: mfaPercentage >= 80,
      title: t('securityPanel.checks.mfa'),
      detail: t('securityPanel.checks.mfaDetail', { percentage: mfaPercentage })
    },
    {
      key: 'highRisk',
      ok: high === 0,
      title: t('securityPanel.checks.highRisk'),
      detail: t('securityPanel.checks.highRiskDetail', { high, medium, low })
    },
    {
      key: 'failed',
      ok: failed === 0,
      title: t('securityPanel.checks.failed'),
      detail: t('securityPanel.checks.failedDetail', { count: failed })
    }
  ];

  return (
    <Card className="p-5">
      <div className="flex flex-col gap-5 lg:flex-row lg:items-center">
        <div className="flex items-center gap-4">
          <ScoreRing score={score} />
          <div className="space-y-1">
            <p className="text-sm font-medium">{t('securityPanel.scoreTitle')}</p>
            <p className="max-w-xs text-xs text-muted-foreground">
              {t('securityPanel.scoreDescription')}
            </p>
            <StatusBadge tone={score >= 85 ? 'success' : score >= 65 ? 'warning' : 'danger'}>
              {score >= 85
                ? t('securityPanel.gradeStrong')
                : score >= 65
                  ? t('securityPanel.gradeFair')
                  : t('securityPanel.gradeAttention')}
            </StatusBadge>
          </div>
        </div>

        <div className="grid flex-1 gap-2 sm:grid-cols-3">
          {checks.map((check) => (
            <div
              key={check.key}
              className="flex items-start gap-2 rounded-md border border-border px-3 py-2"
            >
              {check.ok ? (
                <CheckCircle2Icon className="mt-0.5 size-4 shrink-0 text-success" />
              ) : (
                <ShieldAlertIcon className="mt-0.5 size-4 shrink-0 text-warning" />
              )}
              <div className="min-w-0">
                <p className="text-xs font-medium">{check.title}</p>
                <p className="mt-0.5 text-xs text-muted-foreground">{check.detail}</p>
              </div>
            </div>
          ))}
        </div>
      </div>
    </Card>
  );
}
