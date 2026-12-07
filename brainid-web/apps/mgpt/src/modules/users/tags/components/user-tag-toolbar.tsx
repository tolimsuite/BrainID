import { PlusIcon, RefreshCwIcon } from 'lucide-react';

import { Button } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';

interface UserTagToolbarProps {
  onRefresh: () => void;
  onCreate: () => void;
}

export function UserTagToolbar({ onRefresh, onCreate }: UserTagToolbarProps) {
  const { t } = useI18n();

  return (
    <div className="flex items-center gap-2">
      <Button type="button" variant="outline" size="sm" onClick={onRefresh}>
        <RefreshCwIcon className="size-3.5" />
        {t('tags.refresh')}
      </Button>
      <Button type="button" size="sm" onClick={onCreate}>
        <PlusIcon className="size-3.5" />
        {t('tags.create')}
      </Button>
    </div>
  );
}
