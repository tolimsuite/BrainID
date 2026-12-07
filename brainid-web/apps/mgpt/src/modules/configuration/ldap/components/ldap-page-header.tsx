import { Badge } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { LdapToolbar } from './ldap-toolbar';

interface LdapPageHeaderProps {
  loading: boolean;
  saving: boolean;
  testing: boolean;
  failed: boolean;
  onRefresh: () => void;
  onTest: () => void;
}

export function LdapPageHeader({
  loading,
  saving,
  testing,
  failed,
  onRefresh,
  onTest
}: LdapPageHeaderProps) {
  const { t } = useI18n();

  return (
    <header className="flex flex-wrap items-center justify-between gap-3">
      <div className="flex items-center gap-2">
        <h1 className="font-heading text-2xl font-semibold">{t('ldap.title')}</h1>
        <Badge variant="outline" className="font-normal">
          {t('ldap.systemBadge')}
        </Badge>
      </div>
      <LdapToolbar
        loading={loading}
        saving={saving}
        testing={testing}
        failed={failed}
        onRefresh={onRefresh}
        onTest={onTest}
      />
    </header>
  );
}
