import { Badge, StatusBadge } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { formatDate } from '../../../utils/date';
import type { IdentityVerification } from '../../../utils/uc-api';
import { identityStatusLabelKey, identityStatusTone } from '../model';

function VerificationStatusBadge({ status }: { status: string | undefined }) {
  const { t } = useI18n();
  const labelKey = identityStatusLabelKey(status);

  return (
    <StatusBadge tone={identityStatusTone(status)}>
      {labelKey ? t(labelKey) : (status ?? '—')}
    </StatusBadge>
  );
}

export function VerificationSummary({ verification }: { verification: IdentityVerification }) {
  const { t, locale } = useI18n();

  return (
    <section className="space-y-3 rounded-lg border border-border p-4">
      <div role="status" aria-live="polite" className="flex flex-wrap items-center gap-2">
        <VerificationStatusBadge status={verification.status} />
        <Badge variant="outline">{verification.provider ?? '—'}</Badge>
        {typeof verification.score === 'number' ? (
          <Badge variant="secondary">
            {t('identity.score')}: {verification.score}
          </Badge>
        ) : null}
      </div>
      <dl className="grid gap-3 text-sm sm:grid-cols-2">
        <div className="min-w-0">
          <dt className="text-xs text-muted-foreground">{t('identity.reference')}</dt>
          <dd className="font-mono text-xs break-all">{verification.reference ?? '—'}</dd>
        </div>
        <div>
          <dt className="text-xs text-muted-foreground">{t('identity.createdAt')}</dt>
          <dd>{formatDate(verification.createdDate, locale)}</dd>
        </div>
        {verification.detail ? (
          <div className="sm:col-span-2">
            <dt className="text-xs text-muted-foreground">{t('identity.detail')}</dt>
            <dd className="text-muted-foreground">{verification.detail}</dd>
          </div>
        ) : null}
      </dl>
    </section>
  );
}
