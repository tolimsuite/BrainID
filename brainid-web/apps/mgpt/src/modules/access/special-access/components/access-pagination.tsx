import { ChevronLeftIcon, ChevronRightIcon } from 'lucide-react';

import {
  Button,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { PAGE_SIZES } from '../model';

type AccessPaginationProps = {
  page: number;
  pageSize: number;
  total: number;
  totalPage: number;
  onPageSizeChange(size: number): void;
  onPrevious(): void;
  onNext(): void;
};

export function AccessPagination({
  page,
  pageSize,
  total,
  totalPage,
  onPageSizeChange,
  onPrevious,
  onNext
}: AccessPaginationProps) {
  const { t } = useI18n();

  return (
    <div className="flex flex-wrap items-center justify-between gap-3 border-t border-border p-4 text-sm text-muted-foreground">
      <span>
        {t('accessControl.pagination.summary', {
          page: String(totalPage === 0 ? 0 : page),
          totalPage: String(totalPage),
          total: String(total)
        })}
      </span>
      <div className="flex items-center gap-2">
        <Select value={String(pageSize)} onValueChange={(value) => onPageSizeChange(Number(value))}>
          <SelectTrigger className="w-24">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            {PAGE_SIZES.map((size) => (
              <SelectItem key={size} value={String(size)}>
                {size}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
        <Button
          type="button"
          variant="outline"
          size="icon-sm"
          aria-label={t('accessControl.pagination.previous')}
          disabled={page <= 1}
          onClick={onPrevious}
        >
          <ChevronLeftIcon className="size-4" />
        </Button>
        <Button
          type="button"
          variant="outline"
          size="icon-sm"
          aria-label={t('accessControl.pagination.next')}
          disabled={page >= totalPage}
          onClick={onNext}
        >
          <ChevronRightIcon className="size-4" />
        </Button>
      </div>
    </div>
  );
}
