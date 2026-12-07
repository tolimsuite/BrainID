import { Badge } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { PasswordPolicyToolbar } from './password-policy-toolbar';

interface PasswordPolicyPageHeaderProps {
  loading: boolean;
  saving: boolean;
  failed: boolean;
  onRefresh: () => void;
}

export function PasswordPolicyPageHeader({
  loading,
  saving,
  failed,
  onRefresh
}: PasswordPolicyPageHeaderProps) {
  const { t } = useI18n();

  return (
    <header className="flex flex-wrap items-center justify-between gap-3">
      <div className="flex items-center gap-2">
        <h1 className="font-heading text-2xl font-semibold">{t('passwordPolicy.title')}</h1>
        <Badge variant="outline" className="font-normal">
          {t('passwordPolicy.systemBadge')}
        </Badge>
      </div>
      <PasswordPolicyToolbar
        loading={loading}
        saving={saving}
        failed={failed}
        onRefresh={onRefresh}
      />
    </header>
  );
}
