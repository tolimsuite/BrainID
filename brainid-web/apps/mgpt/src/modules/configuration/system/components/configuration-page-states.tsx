import { Button, Card, Skeleton } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';

export function ConfigurationLoadingCard() {
  return (
    <Card className="space-y-6 p-6">
      {Array.from({ length: 3 }).map((_, section) => (
        <div key={`section-skeleton-${section}`} className="space-y-4">
          <Skeleton className="h-5 w-40" />
          <div className="grid gap-4 sm:grid-cols-2">
            {Array.from({ length: 4 }).map((_, field) => (
              <div key={`field-skeleton-${section}-${field}`} className="space-y-2">
                <Skeleton className="h-4 w-24" />
                <Skeleton className="h-8 w-full" />
              </div>
            ))}
          </div>
        </div>
      ))}
    </Card>
  );
}

interface ConfigurationLoadErrorCardProps {
  onRetry: () => void;
}

export function ConfigurationLoadErrorCard({ onRetry }: ConfigurationLoadErrorCardProps) {
  const { t } = useI18n();

  return (
    <Card className="items-center gap-3 p-10 text-center">
      <p className="text-sm text-muted-foreground">{t('institutionSettings.loadFailed')}</p>
      <Button type="button" variant="outline" size="sm" onClick={onRetry}>
        {t('common.retry')}
      </Button>
    </Card>
  );
}
