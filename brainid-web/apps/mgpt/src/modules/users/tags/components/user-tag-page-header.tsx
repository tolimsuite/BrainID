import { useI18n } from '../../../../i18n';
import { UserTagToolbar } from './user-tag-toolbar';

interface UserTagPageHeaderProps {
  onRefresh: () => void;
  onCreate: () => void;
}

export function UserTagPageHeader({ onRefresh, onCreate }: UserTagPageHeaderProps) {
  const { t } = useI18n();

  return (
    <header className="flex flex-wrap items-center justify-between gap-3">
      <h1 className="font-heading text-2xl font-semibold">{t('tags.title')}</h1>
      <UserTagToolbar onRefresh={onRefresh} onCreate={onCreate} />
    </header>
  );
}
