import { RefreshCwIcon, SaveIcon } from 'lucide-react';

import { Button } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';

interface PasswordPolicyToolbarProps {
  loading: boolean;
  saving: boolean;
  failed: boolean;
  onRefresh: () => void;
}

export function PasswordPolicyToolbar({
  loading,
  saving,
  failed,
  onRefresh
}: PasswordPolicyToolbarProps) {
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
        {t('passwordPolicy.refresh')}
      </Button>
      <Button type="submit" size="sm" disabled={loading || saving || failed}>
        <SaveIcon className="size-3.5" />
        {saving ? t('passwordPolicy.saving') : t('passwordPolicy.save')}
      </Button>
    </div>
  );
}
