import { PlugZapIcon, RefreshCwIcon, SaveIcon } from 'lucide-react';

import { Button } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';

interface LdapToolbarProps {
  loading: boolean;
  saving: boolean;
  testing: boolean;
  failed: boolean;
  onRefresh: () => void;
  onTest: () => void;
}

export function LdapToolbar({
  loading,
  saving,
  testing,
  failed,
  onRefresh,
  onTest
}: LdapToolbarProps) {
  const { t } = useI18n();

  return (
    <div className="flex items-center gap-2">
      <Button
        type="button"
        variant="outline"
        size="sm"
        disabled={loading || saving || testing}
        onClick={onRefresh}
      >
        <RefreshCwIcon className="size-3.5" />
        {t('ldap.refresh')}
      </Button>
      <Button
        type="button"
        variant="outline"
        size="sm"
        disabled={loading || saving || testing || failed}
        onClick={onTest}
      >
        <PlugZapIcon className="size-3.5" />
        {testing ? t('ldap.testing') : t('ldap.test')}
      </Button>
      <Button type="submit" size="sm" disabled={loading || saving || testing || failed}>
        <SaveIcon className="size-3.5" />
        {saving ? t('ldap.saving') : t('ldap.save')}
      </Button>
    </div>
  );
}
