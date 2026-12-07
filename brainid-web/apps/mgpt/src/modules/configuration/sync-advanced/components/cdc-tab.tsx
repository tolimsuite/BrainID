import { Card, Skeleton } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { CdcStatus } from '../../../../services/sync-admin';

export function CdcTab({ status }: { status: CdcStatus | null }) {
  const { t } = useI18n();

  return (
    <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
      {status ? (
        <>
          <Card className="p-4">
            <p className="text-xs text-muted-foreground">{t('syncAdmin.cdc.enabled')}</p>
            <p className="mt-2 text-lg font-semibold">
              {status.enabled ? t('common.yes') : t('common.no')}
            </p>
          </Card>
          <Card className="p-4">
            <p className="text-xs text-muted-foreground">{t('syncAdmin.cdc.received')}</p>
            <p className="mt-2 text-lg font-semibold">{status.received}</p>
          </Card>
          <Card className="p-4">
            <p className="text-xs text-muted-foreground">{t('syncAdmin.cdc.batches')}</p>
            <p className="mt-2 text-lg font-semibold">{status.batches}</p>
          </Card>
          <Card className="p-4">
            <p className="text-xs text-muted-foreground">{t('syncAdmin.cdc.failures')}</p>
            <p className="mt-2 text-lg font-semibold">{status.failures}</p>
          </Card>
        </>
      ) : (
        <Skeleton className="col-span-full h-24" />
      )}
    </div>
  );
}
