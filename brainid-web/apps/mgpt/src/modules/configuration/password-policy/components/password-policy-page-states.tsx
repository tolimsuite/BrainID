import { Button, Card, Skeleton } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';

export function PasswordPolicyLoadingCard() {
  return (
    <Card className="space-y-4 p-6">
      <Skeleton className="h-5 w-40" />
      <div className="grid gap-4 sm:grid-cols-2">
        {Array.from({ length: 6 }).map((_, index) => (
          <div key={`password-policy-skeleton-${index}`} className="space-y-2">
            <Skeleton className="h-4 w-24" />
            <Skeleton className="h-8 w-full" />
          </div>
        ))}
      </div>
    </Card>
  );
}

interface PasswordPolicyLoadErrorCardProps {
  onRetry: () => void;
}

export function PasswordPolicyLoadErrorCard({ onRetry }: PasswordPolicyLoadErrorCardProps) {
  const { t } = useI18n();

  return (
    <Card className="items-center gap-3 p-10 text-center">
      <p className="text-sm text-muted-foreground">{t('passwordPolicy.loadFailed')}</p>
      <Button type="button" variant="outline" size="sm" onClick={onRetry}>
        {t('common.retry')}
      </Button>
    </Card>
  );
}
