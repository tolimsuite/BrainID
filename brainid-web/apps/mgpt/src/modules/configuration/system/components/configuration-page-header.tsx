import { useI18n } from '../../../../i18n';
import { ConfigurationToolbar } from './configuration-toolbar';

interface ConfigurationPageHeaderProps {
  loading: boolean;
  saving: boolean;
  failed: boolean;
  canReset: boolean;
  onRefresh: () => void;
  onReset: () => void;
}

export function ConfigurationPageHeader({
  loading,
  saving,
  failed,
  canReset,
  onRefresh,
  onReset
}: ConfigurationPageHeaderProps) {
  const { t } = useI18n();

  return (
    <header className="flex flex-wrap items-center justify-between gap-3">
      <h1 className="font-heading text-2xl font-semibold">{t('institutionSettings.title')}</h1>
      <ConfigurationToolbar
        loading={loading}
        saving={saving}
        failed={failed}
        canReset={canReset}
        onRefresh={onRefresh}
        onReset={onReset}
      />
    </header>
  );
}
