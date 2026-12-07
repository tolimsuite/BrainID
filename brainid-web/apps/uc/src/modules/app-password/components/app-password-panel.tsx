import { Button, StatusBadge } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import type { AppPasswordStatus } from '../../../utils/uc-api';
import { AppPasswordForm } from './app-password-form';

type AppPasswordPanelProps = {
  status: AppPasswordStatus;
  clearing: boolean;
  applyStatus: (status: AppPasswordStatus) => void;
  onRequestClear: () => void;
};

export function AppPasswordPanel({
  status,
  clearing,
  applyStatus,
  onRequestClear
}: AppPasswordPanelProps) {
  const { t } = useI18n();

  return (
    <>
      <div className="flex flex-wrap items-center gap-3">
        <span role="status" aria-live="polite">
          <StatusBadge tone={status.configured ? 'success' : 'neutral'}>
            {status.configured ? t('appPassword.configured') : t('appPassword.notConfigured')}
          </StatusBadge>
        </span>
        {status.configured ? (
          <Button
            type="button"
            variant="destructive"
            size="sm"
            disabled={clearing}
            onClick={onRequestClear}
          >
            {t('appPassword.clear')}
          </Button>
        ) : null}
      </div>
      <AppPasswordForm applyStatus={applyStatus} />
    </>
  );
}
