import { Button } from '@brainid/share-ui';
import { CircleAlertIcon, Loader2Icon } from 'lucide-react';

import { StatusLayout } from '../../../components/status-layout';
import { useI18n } from '../../../i18n';

type HandoffStatusProps = {
  forbidden: boolean;
  retrying: boolean;
  onRetry: () => void;
  onBack: () => void;
};

export function HandoffStatus({ forbidden, retrying, onRetry, onBack }: HandoffStatusProps) {
  const { t } = useI18n();

  return (
    <StatusLayout>
      <div className="flex flex-col items-center gap-3 text-center">
        <span className="grid size-12 place-items-center rounded-full bg-destructive/10 text-destructive">
          <CircleAlertIcon className="size-6" />
        </span>
        <div className="space-y-1">
          <h1 className="text-xl font-semibold">{t('login.handoffTitle')}</h1>
          <p className="text-sm text-muted-foreground">
            {forbidden ? t('login.handoffForbidden') : t('login.handoffFailed')}
          </p>
        </div>
        <div className="mt-2 flex flex-col gap-2 sm:flex-row">
          {!forbidden ? (
            <Button
              type="button"
              className="bg-brand px-6 text-brand-foreground hover:bg-brand/90"
              disabled={retrying}
              onClick={onRetry}
            >
              {retrying ? <Loader2Icon className="size-4 animate-spin" /> : null}
              {t('login.handoffRetry')}
            </Button>
          ) : null}
          <Button type="button" variant={forbidden ? 'default' : 'outline'} onClick={onBack}>
            {t('login.handoffBack')}
          </Button>
        </div>
      </div>
    </StatusLayout>
  );
}
