import { Button, Skeleton } from '@brainid/share-ui';
import { CircleAlertIcon, Loader2Icon } from 'lucide-react';

import { OAuthShell } from '../../../components/oauth-shell';
import { useI18n } from '../../../i18n';

type TrustStatusProps = {
  failed: boolean;
  onBack: () => void;
};

export function TrustStatus({ failed, onBack }: TrustStatusProps) {
  const { t } = useI18n();

  return (
    <OAuthShell>
      {failed ? (
        <div className="flex flex-col items-center gap-3 text-center">
          <span className="grid size-12 place-items-center rounded-full bg-destructive/10 text-destructive">
            <CircleAlertIcon className="size-6" />
          </span>
          <div className="space-y-1">
            <h1 className="text-xl font-semibold">{t('error.title')}</h1>
            <p className="text-sm text-muted-foreground">{t('trust.failed')}</p>
          </div>
          <Button
            className="mt-2 w-full bg-brand text-brand-foreground hover:bg-brand/90"
            onClick={onBack}
          >
            {t('error.back')}
          </Button>
        </div>
      ) : (
        <div className="flex flex-col items-center gap-3 text-center">
          <span className="grid size-12 place-items-center rounded-full bg-muted text-muted-foreground">
            <Loader2Icon className="size-6 animate-spin" />
          </span>
          <p className="text-sm text-muted-foreground">{t('trust.processing')}</p>
          <div className="w-full space-y-2">
            <Skeleton className="h-9 w-full" />
            <Skeleton className="h-9 w-full" />
          </div>
        </div>
      )}
    </OAuthShell>
  );
}
