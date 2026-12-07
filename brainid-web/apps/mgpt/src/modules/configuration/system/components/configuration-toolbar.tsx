import { RefreshCwIcon, RotateCcwIcon, SaveIcon } from 'lucide-react';

import { Button } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';

interface ConfigurationToolbarProps {
  loading: boolean;
  saving: boolean;
  failed: boolean;
  canReset: boolean;
  onRefresh: () => void;
  onReset: () => void;
}

export function ConfigurationToolbar({
  loading,
  saving,
  failed,
  canReset,
  onRefresh,
  onReset
}: ConfigurationToolbarProps) {
  const { t } = useI18n();

  return (
    <div className="flex items-center gap-2">
      <Button
        type="button"
        variant="outline"
        size="sm"
        disabled={loading || saving}
        onClick={onRefresh}
      >
        <RefreshCwIcon className="size-3.5" />
        {t('institutionSettings.refresh')}
      </Button>
      <Button
        type="button"
        variant="outline"
        size="sm"
        disabled={loading || saving || !canReset}
        onClick={onReset}
      >
        <RotateCcwIcon className="size-3.5" />
        {t('institutionSettings.reset')}
      </Button>
      <Button type="submit" size="sm" disabled={loading || saving || failed}>
        <SaveIcon className="size-3.5" />
        {saving ? t('institutionSettings.saving') : t('institutionSettings.save')}
      </Button>
    </div>
  );
}
