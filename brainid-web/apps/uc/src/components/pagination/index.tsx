import { Button } from '@brainid/share-ui';
import { ChevronLeftIcon, ChevronRightIcon } from 'lucide-react';

import { useI18n } from '../../i18n';

type PaginationProps = {
  page: number;
  totalPages: number;
  onPageChange: (page: number) => void;
  disabled?: boolean;
};

export function Pagination({ page, totalPages, onPageChange, disabled }: PaginationProps) {
  const { t } = useI18n();

  if (totalPages <= 1) {
    return null;
  }

  return (
    <div className="flex items-center justify-end gap-2">
      <Button
        type="button"
        variant="outline"
        size="sm"
        disabled={disabled || page <= 1}
        onClick={() => onPageChange(page - 1)}
      >
        <ChevronLeftIcon className="size-4" aria-hidden />
        {t('common.previous')}
      </Button>
      <span className="text-xs text-muted-foreground">
        {t('common.pageOf', { page, total: totalPages })}
      </span>
      <Button
        type="button"
        variant="outline"
        size="sm"
        disabled={disabled || page >= totalPages}
        onClick={() => onPageChange(page + 1)}
      >
        {t('common.next')}
        <ChevronRightIcon className="size-4" aria-hidden />
      </Button>
    </div>
  );
}
