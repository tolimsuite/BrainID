import { LogOutIcon } from 'lucide-react';

import type { HistoryLoginView } from '@brainid/api-client';
import {
  Badge,
  Button,
  Skeleton,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { formatDate } from '../../../../utils/date';
import { locationLabel, resolveLoginTypeLabel, type SelectOption } from '../model';

interface SessionTableProps {
  rows: HistoryLoginView[];
  loading: boolean;
  failed: boolean;
  loginTypeItems: SelectOption[];
  onRetry: () => void;
  onTerminate: (session: HistoryLoginView) => void;
}

export function SessionTable({
  rows,
  loading,
  failed,
  loginTypeItems,
  onRetry,
  onTerminate
}: SessionTableProps) {
  const { t, locale } = useI18n();

  return (
    <Table stickyLastColumn>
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
                <Button type="button" variant="outline" size="sm" onClick={onRetry}>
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
                  {resolveLoginTypeLabel(loginTypeItems, session.loginType)}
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
                    onClick={() => onTerminate(session)}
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
  );
}
