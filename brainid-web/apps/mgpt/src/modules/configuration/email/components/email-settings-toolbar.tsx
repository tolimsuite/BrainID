import { RefreshCwIcon, SaveIcon } from 'lucide-react';

import { Badge, Button } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';

interface EmailSettingsToolbarProps {
  loading: boolean;
  saving: boolean;
  failed: boolean;
  onRefresh: () => void;
}

export function EmailSettingsToolbar({
  loading,
  saving,
  failed,
  onRefresh
}: EmailSettingsToolbarProps) {
  const { t } = useI18n();

  return (
    <header className="flex flex-wrap items-center justify-between gap-3">
      <div className="flex items-center gap-2">
        <h1 className="font-heading text-2xl font-semibold">{t('emailSettings.title')}</h1>
        <Badge variant="outline" className="font-normal">
          {t('emailSettings.systemBadge')}
        </Badge>
      </div>
      <div className="flex items-center gap-2">
        <Button
          type="button"
          variant="outline"
          size="sm"
          disabled={loading || saving}
          onClick={onRefresh}
        >
          <RefreshCwIcon className="size-3.5" />
          {t('emailSettings.refresh')}
        </Button>
        <Button type="submit" size="sm" disabled={loading || saving || failed}>
          <SaveIcon className="size-3.5" />
          {saving ? t('emailSettings.saving') : t('emailSettings.save')}
        </Button>
      </div>
    </header>
  );
}
