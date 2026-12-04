import { useEffect, useState, type FormEvent, type ReactNode } from 'react';

import { ChevronLeftIcon, ChevronRightIcon, RefreshCwIcon, SearchIcon } from 'lucide-react';

import type { HistoryQuery } from '@brainid/api-client';
import {
  Badge,
  Button,
  Card,
  DateRangePicker,
  type DateRangeValue,
  Input,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
  Skeleton,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
  toast
} from '@brainid/share-ui';

import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { i18n, useI18n } from '../../i18n';
import { describeError } from '../../utils/errors';

const PAGE_SIZES = [10, 20, 50];
const RESULT_ALL = 'all';

export type AuditLogColumn<T> = {
  key: string;
  header: ReactNode;
  cell: (row: T) => ReactNode;
  className?: string;
  headClassName?: string;
};

export type AuditLogResultOption = {
  value: string;
  label: string;
};

export type AuditLogPageData<T> = {
  rows?: T[];
  total?: number;
  totalPage?: number;
};

export type AuditLogListProps<T> = {
  title: string;
  searchKey: 'username' | 'displayName' | 'objectName';
  searchPlaceholder: string;
  dateRange?: boolean;
  resultOptions?: ReadonlyArray<AuditLogResultOption>;
  columns: ReadonlyArray<AuditLogColumn<T>>;
  rowKey: (row: T) => string;
  fetchPage: (query: HistoryQuery) => Promise<AuditLogPageData<T>>;
  emptyText: string;
  loadFailedText: string;
};

export function AuditResultBadge({
  value,
  successText,
  failText
}: {
  value: string | undefined;
  successText: string;
  failText: string;
}) {
  const normalized = (value ?? '').toLowerCase();
  if (!normalized) {
    return <span className="text-xs text-muted-foreground">—</span>;
  }
  const success = normalized === 'success';
  const failed = ['fail', 'failure', 'error', 'failed'].includes(normalized);
  return (
    <Badge
      variant="outline"
      className={
        success
          ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
          : failed
            ? 'border-transparent bg-destructive/10 text-destructive'
            : 'border-transparent bg-muted text-muted-foreground'
      }
    >
      {success ? successText : failed ? failText : value}
    </Badge>
  );
}

export function AuditLogList<T>({
  title,
  searchKey,
  searchPlaceholder,
  dateRange = true,
  resultOptions,
  columns,
  rowKey,
  fetchPage,
  emptyText,
  loadFailedText
}: AuditLogListProps<T>) {
  const { t, locale } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [rows, setRows] = useState<T[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [dateRangeValue, setDateRangeValue] = useState<DateRangeValue | null>(null);
  const [result, setResult] = useState(RESULT_ALL);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    const query: HistoryQuery = {
      pageNumber: page,
      pageSize,
      [searchKey]: search || undefined,
      result: resultOptions && result !== RESULT_ALL ? result : undefined,
      startDate: dateRange && dateRangeValue ? `${dateRangeValue.start} 00:00:00` : undefined,
      endDate: dateRange && dateRangeValue ? `${dateRangeValue.end} 23:59:59` : undefined
    };

    fetchPage(query)
      .then((data) => {
        if (!active) {
          return;
        }
        setRows(data.rows ?? []);
        setTotal(data.total ?? 0);
        setTotalPage(data.totalPage ?? 0);
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setFailed(true);
        toast.error(loadFailedText, {
          id: 'audit-log-load',
          description: describeError(error, loadFailedText),
          action: {
            label: i18n.t('common.retry'),
            onClick: () => setReloadNonce((value) => value + 1)
          }
        });
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [
    dateRange,
    dateRangeValue,
    fetchPage,
    page,
    pageSize,
    reloadNonce,
    result,
    resultOptions,
    search,
    searchKey,
    loadFailedText
  ]);

  const resultItems = resultOptions
    ? [
        { value: RESULT_ALL, label: t('logs.results.all') },
        ...resultOptions.map((option) => ({ value: option.value, label: option.label }))
      ]
    : [];

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setPage(1);
    setSearch(searchInput.trim());
  }

  const columnCount = columns.length;

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{title}</h1>
        <Button
          type="button"
          variant="outline"
          size="sm"
          onClick={() => setReloadNonce((value) => value + 1)}
        >
          <RefreshCwIcon className="size-3.5" />
          {t('logs.refresh')}
        </Button>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <div className="flex flex-wrap items-center gap-2 border-b p-3">
          <form onSubmit={handleSearch} className="flex flex-1 items-center gap-2">
            <Input
              value={searchInput}
              onChange={(event) => setSearchInput(event.target.value)}
              placeholder={searchPlaceholder}
              className="h-8 max-w-xs"
            />
            <Button type="submit" variant="outline" size="sm">
              <SearchIcon className="size-3.5" />
              {t('logs.search')}
            </Button>
          </form>
          {dateRange ? (
            <DateRangePicker
              value={dateRangeValue}
              onChange={(next) => {
                setDateRangeValue(next);
                setPage(1);
              }}
              placeholder={t('logs.dateRange')}
              clearLabel={t('logs.clear')}
              title={t('logs.dateRange')}
              locale={locale}
            />
          ) : null}
          {resultOptions ? (
            <Select
              value={result}
              onValueChange={(value) => {
                if (!value) {
                  return;
                }
                setResult(String(value));
                setPage(1);
              }}
              items={resultItems}
            >
              <SelectTrigger size="sm" className="w-28">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                {resultItems.map((item) => (
                  <SelectItem key={item.value} value={item.value}>
                    {item.label}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          ) : null}
        </div>

        <Table>
          <TableHeader>
            <TableRow>
              {columns.map((column) => (
                <TableHead key={column.key} className={column.headClassName}>
                  {column.header}
                </TableHead>
              ))}
            </TableRow>
          </TableHeader>
          <TableBody>
            {loading ? (
              Array.from({ length: 5 }).map((_, index) => (
                <TableRow key={`skeleton-${index}`}>
                  <TableCell colSpan={columnCount}>
                    <Skeleton className="h-5 w-full" />
                  </TableCell>
                </TableRow>
              ))
            ) : rows.length === 0 ? (
              <TableRow>
                <TableCell
                  colSpan={columnCount}
                  className="py-10 text-center text-sm text-muted-foreground"
                >
                  {failed ? (
                    <Button
                      type="button"
                      variant="outline"
                      size="sm"
                      onClick={() => setReloadNonce((value) => value + 1)}
                    >
                      {t('common.retry')}
                    </Button>
                  ) : (
                    emptyText
                  )}
                </TableCell>
              </TableRow>
            ) : (
              rows.map((row) => (
                <TableRow key={rowKey(row)}>
                  {columns.map((column) => (
                    <TableCell key={column.key} className={column.className}>
                      {column.cell(row)}
                    </TableCell>
                  ))}
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>

        <div className="flex flex-wrap items-center justify-between gap-3 border-t bg-muted/20 px-3 py-2">
          <p className="text-xs text-muted-foreground">
            {t('logs.pagination.summary', {
              page,
              totalPage: Math.max(totalPage, 1),
              total
            })}
          </p>
          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">{t('logs.pagination.pageSize')}</span>
            <Select
              value={String(pageSize)}
              onValueChange={(value) => {
                if (!value) {
                  return;
                }
                setPageSize(Number(value));
                setPage(1);
              }}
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
              onClick={() => setPage((current) => Math.max(1, current - 1))}
            >
              <ChevronLeftIcon className="size-3.5" />
              {t('logs.pagination.previous')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={page >= Math.max(totalPage, 1) || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              {t('logs.pagination.next')}
              <ChevronRightIcon className="size-3.5" />
            </Button>
          </div>
        </div>
      </Card>
    </div>
  );
}

export function formatLogTime(value: string | undefined, locale: string, fallback = '—'): string {
  if (!value) {
    return fallback;
  }
  const normalized = value.includes('T') ? value : value.replace(' ', 'T');
  const date = new Date(normalized);
  if (Number.isNaN(date.getTime())) {
    return value;
  }
  return new Intl.DateTimeFormat(locale === 'en' ? 'en-US' : 'zh-CN', {
    dateStyle: 'medium',
    timeStyle: 'medium'
  }).format(date);
}
