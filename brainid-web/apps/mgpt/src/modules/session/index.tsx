import { useEffect, useMemo, useState, type FormEvent } from 'react';

import {
  ChevronLeftIcon,
  ChevronRightIcon,
  LogOutIcon,
  RefreshCwIcon,
  SearchIcon
} from 'lucide-react';

import type { HistoryLoginView } from '@brainid/api-client';
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  Badge,
  Button,
  Card,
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
import { fetchSessions, terminateSessions } from '../../services/sessions';
import { describeError } from '../../utils/errors';

const PAGE_SIZES = [10, 20, 50];
const LOGIN_TYPE_ALL = 'all';

const LOGIN_TYPE_OPTIONS = [
  { value: 'Local Login', labelKey: 'sessions.loginTypes.local' },
  { value: 'Social Sign On', labelKey: 'sessions.loginTypes.social' },
  { value: 'Congress', labelKey: 'sessions.loginTypes.congress' },
  { value: 'RemeberMe', labelKey: 'sessions.loginTypes.rememberMe' },
  { value: 'Desktop', labelKey: 'sessions.loginTypes.desktop' },
  { value: 'CAS', labelKey: 'sessions.loginTypes.cas' },
  { value: 'SAML v2.0 Trust', labelKey: 'sessions.loginTypes.samlTrust' },
  { value: 'Jwt', labelKey: 'sessions.loginTypes.jwt' }
] as const;

function formatDate(value: string | undefined, locale: string): string {
  if (!value) {
    return '—';
  }
  const normalized = value.includes('T') ? value : value.replace(' ', 'T');
  const date = new Date(normalized);
  if (Number.isNaN(date.getTime())) {
    return value;
  }
  return new Intl.DateTimeFormat(locale === 'en' ? 'en-US' : 'zh-CN', {
    dateStyle: 'medium',
    timeStyle: 'short'
  }).format(date);
}

function locationLabel(session: HistoryLoginView): string {
  if (session.location) {
    return session.location;
  }
  const parts = [session.city, session.province, session.country].filter(Boolean);
  return parts.join(' · ') || '—';
}

export function SessionPage() {
  const { t, locale } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });

  const [rows, setRows] = useState<HistoryLoginView[]>([]);
  const [total, setTotal] = useState(0);
  const [totalPage, setTotalPage] = useState(0);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [loginTypeFilter, setLoginTypeFilter] = useState(LOGIN_TYPE_ALL);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [terminateTarget, setTerminateTarget] = useState<HistoryLoginView | null>(null);
  const [terminating, setTerminating] = useState(false);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setFailed(false);

    fetchSessions({
      pageNumber: page,
      pageSize,
      username: search || undefined,
      loginType: loginTypeFilter === LOGIN_TYPE_ALL ? undefined : loginTypeFilter
    })
      .then((result) => {
        if (!active) {
          return;
        }
        setRows(result.rows ?? []);
        setTotal(result.total ?? 0);
        setTotalPage(result.totalPage ?? 0);
      })
      .catch((error) => {
        if (!active) {
          return;
        }
        setFailed(true);
        const message = describeError(error, i18n.t('sessions.loadFailed'));
        toast.error(i18n.t('sessions.loadFailed'), {
          id: 'sessions-load',
          description: message,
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
  }, [loginTypeFilter, page, pageSize, reloadNonce, search]);

  const loginTypeItems = useMemo(
    () => [
      { value: LOGIN_TYPE_ALL, label: t('sessions.loginTypes.all') },
      ...LOGIN_TYPE_OPTIONS.map((item) => ({ value: item.value, label: t(item.labelKey) }))
    ],
    [t]
  );

  function loginTypeLabel(value: string | undefined): string {
    return loginTypeItems.find((item) => item.value === value)?.label ?? value ?? '—';
  }

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setPage(1);
    setSearch(searchInput.trim());
  }

  async function confirmTerminate() {
    const sessionId = terminateTarget?.sessionId ?? terminateTarget?.id;
    if (!sessionId || terminating) {
      return;
    }
    setTerminating(true);
    try {
      await terminateSessions(sessionId);
      toast.success(t('sessions.terminated'), { id: 'session-terminate' });
      setTerminateTarget(null);
      if (rows.length === 1 && page > 1) {
        setPage((current) => current - 1);
      } else {
        setReloadNonce((value) => value + 1);
      }
    } catch (error) {
      toast.error(describeError(error, t('sessions.terminateFailed')), {
        id: 'session-terminate'
      });
    } finally {
      setTerminating(false);
    }
  }

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('sessions.title')}</h1>
        <Button
          type="button"
          variant="outline"
          size="sm"
          onClick={() => setReloadNonce((value) => value + 1)}
        >
          <RefreshCwIcon className="size-3.5" />
          {t('sessions.refresh')}
        </Button>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <div className="flex flex-wrap items-center gap-2 border-b p-3">
          <form onSubmit={handleSearch} className="flex flex-1 items-center gap-2">
            <Input
              value={searchInput}
              onChange={(event) => setSearchInput(event.target.value)}
              placeholder={t('sessions.searchPlaceholder')}
              className="h-8 max-w-xs"
            />
            <Button type="submit" variant="outline" size="sm">
              <SearchIcon className="size-3.5" />
              {t('sessions.search')}
            </Button>
          </form>
          <Select
            value={loginTypeFilter}
            onValueChange={(value) => {
              if (!value) {
                return;
              }
              setLoginTypeFilter(String(value));
              setPage(1);
            }}
            items={loginTypeItems}
          >
            <SelectTrigger size="sm" className="w-40">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {loginTypeItems.map((item) => (
                <SelectItem key={item.value} value={item.value}>
                  {item.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </div>

        <Table>
          <TableHeader>
            <TableRow>
              <TableHead>{t('sessions.columns.user')}</TableHead>
              <TableHead>{t('sessions.columns.loginType')}</TableHead>
              <TableHead>{t('sessions.columns.source')}</TableHead>
              <TableHead>{t('sessions.columns.client')}</TableHead>
              <TableHead>{t('sessions.columns.application')}</TableHead>
              <TableHead>{t('sessions.columns.loginTime')}</TableHead>
              <TableHead className="text-right">{t('sessions.columns.actions')}</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {loading ? (
              Array.from({ length: 5 }).map((_, index) => (
                <TableRow key={`skeleton-${index}`}>
                  <TableCell colSpan={7}>
                    <Skeleton className="h-5 w-full" />
                  </TableCell>
                </TableRow>
              ))
            ) : rows.length === 0 ? (
              <TableRow>
                <TableCell colSpan={7} className="py-10 text-center text-sm text-muted-foreground">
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
                    t('sessions.empty')
                  )}
                </TableCell>
              </TableRow>
            ) : (
              rows.map((session) => (
                <TableRow key={session.id ?? session.sessionId}>
                  <TableCell>
                    <div className="flex items-center gap-2">
                      <div className="min-w-0">
                        <p className="truncate font-medium">
                          {session.displayName || session.username || '—'}
                        </p>
                        <p className="truncate text-xs text-muted-foreground">
                          {session.username || '—'}
                        </p>
                      </div>
                      <Badge
                        variant="outline"
                        className="border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400"
                      >
                        {t('sessions.online')}
                      </Badge>
                    </div>
                  </TableCell>
                  <TableCell>
                    <Badge variant="outline" className="font-normal">
                      {loginTypeLabel(session.loginType)}
                    </Badge>
                  </TableCell>
                  <TableCell>
                    <p className="font-mono text-xs">{session.sourceIp || '—'}</p>
                    <p className="text-xs text-muted-foreground">{locationLabel(session)}</p>
                  </TableCell>
                  <TableCell className="text-sm text-muted-foreground">
                    {[session.browser, session.platform].filter(Boolean).join(' · ') || '—'}
                  </TableCell>
                  <TableCell className="text-sm text-muted-foreground">
                    {session.application || '—'}
                  </TableCell>
                  <TableCell className="whitespace-nowrap text-xs text-muted-foreground">
                    {formatDate(session.loginTime, locale)}
                  </TableCell>
                  <TableCell>
                    <div className="flex justify-end">
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        aria-label={t('sessions.terminate')}
                        className="text-destructive hover:text-destructive"
                        onClick={() => setTerminateTarget(session)}
                      >
                        <LogOutIcon className="size-4" />
                        {t('sessions.terminate')}
                      </Button>
                    </div>
                  </TableCell>
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>

        <div className="flex flex-wrap items-center justify-between gap-3 border-t bg-muted/20 px-3 py-2">
          <p className="text-xs text-muted-foreground">
            {t('sessions.pagination.summary', {
              page,
              totalPage: Math.max(totalPage, 1),
              total
            })}
          </p>
          <div className="flex items-center gap-2">
            <span className="text-xs text-muted-foreground">
              {t('sessions.pagination.pageSize')}
            </span>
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
              {t('sessions.pagination.previous')}
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              disabled={page >= Math.max(totalPage, 1) || loading}
              onClick={() => setPage((current) => current + 1)}
            >
              {t('sessions.pagination.next')}
              <ChevronRightIcon className="size-3.5" />
            </Button>
          </div>
        </div>
      </Card>

      <AlertDialog
        open={Boolean(terminateTarget)}
        onOpenChange={(open) => {
          if (!open && !terminating) {
            setTerminateTarget(null);
          }
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{t('sessions.terminateDialog.title')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('sessions.terminateDialog.description', {
                user:
                  terminateTarget?.displayName ||
                  terminateTarget?.username ||
                  terminateTarget?.userId ||
                  ''
              })}
            </AlertDialogDescription>
            <p className="text-xs text-muted-foreground">{t('sessions.terminateDialog.hint')}</p>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={terminating}>
              {t('sessions.terminateDialog.cancel')}
            </AlertDialogCancel>
            <AlertDialogAction
              disabled={terminating}
              onClick={(event) => {
                event.preventDefault();
                void confirmTerminate();
              }}
            >
              {t('sessions.terminateDialog.confirm')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
