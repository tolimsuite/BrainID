import { Button } from '@brainid/share-ui';
import { CircleAlertIcon, Loader2Icon } from 'lucide-react';

import { AuthPageHeader } from '../../../components/auth-page-header';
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
        <AuthPageHeader
          tone="danger"
          icon={<CircleAlertIcon className="size-6" />}
          title={t('login.handoffTitle')}
          description={forbidden ? t('login.handoffForbidden') : t('login.handoffFailed')}
        />
        <div className="mt-2 flex flex-col gap-2 sm:flex-row">
          {!forbidden ? (
            <Button
              type="button"
              variant="brand"
              className="px-6"
              disabled={retrying}
              onClick={onRetry}
            >
              {retrying ? <Loader2Icon className="size-4 animate-spin" aria-hidden /> : null}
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
