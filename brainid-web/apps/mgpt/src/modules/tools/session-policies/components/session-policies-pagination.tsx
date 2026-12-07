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

interface SessionPoliciesPaginationProps {
  page: number;
  pageSize: number;
  total: number;
  totalPage: number;
  loading: boolean;
  onPageSizeChange: (value: string | null) => void;
  onPrevious: () => void;
  onNext: () => void;
}

export function SessionPoliciesPagination({
  page,
  pageSize,
  total,
  totalPage,
  loading,
  onPageSizeChange,
  onPrevious,
  onNext
}: SessionPoliciesPaginationProps) {
  const { t } = useI18n();

  return (
    <div className="flex flex-wrap items-center justify-between gap-3 border-t bg-muted/20 px-3 py-2">
      <p className="text-xs text-muted-foreground">
        {t('sessionPolicies.pagination.summary', {
          page,
          totalPage: Math.max(totalPage, 1),
          total
        })}
      </p>
      <div className="flex items-center gap-2">
        <span className="text-xs text-muted-foreground">
          {t('sessionPolicies.pagination.pageSize')}
        </span>
        <Select
          value={String(pageSize)}
          onValueChange={onPageSizeChange}
          items={PAGE_SIZES.map((size) => ({ value: String(size), label: String(size) }))}
        >
          <SelectTrigger size="sm" className="w-20">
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
          size="sm"
          disabled={page <= 1 || loading}
          onClick={onPrevious}
        >
          <ChevronLeftIcon className="size-3.5" />
          {t('sessionPolicies.pagination.previous')}
        </Button>
        <Button
          type="button"
          variant="outline"
          size="sm"
          disabled={page >= Math.max(totalPage, 1) || loading}
          onClick={onNext}
        >
          {t('sessionPolicies.pagination.next')}
          <ChevronRightIcon className="size-3.5" />
        </Button>
      </div>
    </div>
  );
}
