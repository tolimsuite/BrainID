import type { LoginHistory } from '@brainid/api-client';
import { Badge } from '@brainid/share-ui';

import { AuditLogList, formatLogTime, type AuditLogColumn } from '../../../components/audit-log';
import { useI18n } from '../../../i18n';
import { fetchLoginHistory } from '../../../services/history';

const LOGIN_RESULT_KEYS: Record<string, string> = {
  success: 'success',
  fail: 'fail',
  'password error': 'passwordError',
  'user not exist': 'userNotExist',
  locked: 'locked',
  inactive: 'inactive'
};

const LOGIN_TYPE_KEYS: Record<string, string> = {
  'Local Login': 'sessions.loginTypes.local',
  'Social Sign On': 'sessions.loginTypes.social',
  Congress: 'sessions.loginTypes.congress',
  RemeberMe: 'sessions.loginTypes.rememberMe',
  Desktop: 'sessions.loginTypes.desktop',
  CAS: 'sessions.loginTypes.cas',
  'SAML v2.0 Trust': 'sessions.loginTypes.samlTrust',
  Jwt: 'sessions.loginTypes.jwt'
};

function locationLabel(entry: LoginHistory): string {
  if (entry.location) {
    return entry.location;
  }
  return [entry.city, entry.province, entry.country].filter(Boolean).join(' · ') || '—';
}

export function LoginLogsPage() {
  const { t, locale } = useI18n();

  const columns: AuditLogColumn<LoginHistory>[] = [
    {
      key: 'user',
      header: t('logs.login.columns.user'),
      cell: (row) => (
        <div className="min-w-0 max-w-xs">
          <p className="truncate font-medium">{row.displayName || row.username || '—'}</p>
          <p className="truncate text-xs text-muted-foreground">{row.username || '—'}</p>
        </div>
      )
    },
    {
      key: 'result',
      header: t('logs.login.columns.result'),
      cell: (row) => {
        const message = (row.message ?? '').trim();
        if (!message) {
          return <span className="text-xs text-muted-foreground">—</span>;
        }
        const normalized = message.toLowerCase();
        const labelKey = LOGIN_RESULT_KEYS[normalized];
        const success = normalized === 'success';
        return (
          <div className="space-y-1">
            <Badge
              variant="outline"
              className={
                success
                  ? 'border-transparent bg-emerald-500/10 text-emerald-600 dark:text-emerald-400'
                  : 'border-transparent bg-destructive/10 text-destructive'
              }
            >
              {labelKey ? t(`logs.login.results.${labelKey}`) : message}
            </Badge>
            {row.code && !success ? (
              <p className="text-xs text-muted-foreground">{row.code}</p>
            ) : null}
          </div>
        );
      }
    },
    {
      key: 'loginType',
      header: t('logs.login.columns.loginType'),
      cell: (row) => {
        const labelKey = row.loginType ? LOGIN_TYPE_KEYS[row.loginType] : undefined;
        return (
          <Badge variant="outline" className="font-normal">
            {labelKey ? t(labelKey) : row.loginType || '—'}
          </Badge>
        );
      }
    },
    {
      key: 'source',
      header: t('logs.login.columns.source'),
      cell: (row) => (
        <div className="min-w-0 max-w-xs">
          <p className="truncate font-mono text-xs">{row.sourceIp || '—'}</p>
          <p className="truncate text-xs text-muted-foreground">{locationLabel(row)}</p>
        </div>
      )
    },
    {
      key: 'client',
      header: t('logs.login.columns.client'),
      cell: (row) => (
        <span className="text-sm text-muted-foreground">
          {[row.browser, row.platform].filter(Boolean).join(' · ') || '—'}
        </span>
      )
    },
    {
      key: 'application',
      header: t('logs.login.columns.application'),
      cell: (row) => <span className="text-sm text-muted-foreground">{row.application || '—'}</span>
    },
    {
      key: 'loginTime',
      header: t('logs.login.columns.loginTime'),
      cell: (row) => (
        <span className="whitespace-nowrap text-xs text-muted-foreground">
          {formatLogTime(row.loginTime, locale)}
        </span>
      )
    },
    {
      key: 'logoutTime',
      header: t('logs.login.columns.logoutTime'),
      cell: (row) => (
        <span className="whitespace-nowrap text-xs text-muted-foreground">
          {formatLogTime(row.logoutTime, locale)}
        </span>
      )
    }
  ];

  return (
    <AuditLogList<LoginHistory>
      title={t('logs.login.title')}
      searchKey="username"
      searchPlaceholder={t('logs.login.searchPlaceholder')}
      columns={columns}
      rowKey={(row) => row.id ?? ''}
      fetchPage={fetchLoginHistory}
      emptyText={t('logs.login.empty')}
      loadFailedText={t('logs.login.loadFailed')}
    />
  );
}
