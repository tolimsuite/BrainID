import { Link } from '@tanstack/react-router';

import { ArrowRightIcon } from 'lucide-react';

import {
  Button,
  Card,
  CardAction,
  CardContent,
  CardDescription,
  CardHeader,
  StatusBadge
} from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { formatDate } from '../../../utils/date';
import type { UcTokenPage } from '../../../utils/uc-api';

type RecentTokensProps = {
  tokens: UcTokenPage | null;
};

export function RecentTokens({ tokens }: RecentTokensProps) {
  const { t, locale } = useI18n();

  return (
    <Card>
      <CardHeader>
        <h2 className="font-heading text-lg font-semibold">{t('overview.recentTokens')}</h2>
        <CardDescription>{t('overview.recentTokensDescription')}</CardDescription>
        <CardAction>
          <Button type="button" variant="ghost" size="sm" render={<Link to="/tokens" />}>
            {t('overview.viewAll')}
            <ArrowRightIcon className="size-4" aria-hidden />
          </Button>
        </CardAction>
      </CardHeader>
      <CardContent>
        {!tokens ? (
          <p className="text-sm text-muted-foreground">{t('overview.tokensUnavailable')}</p>
        ) : tokens.items.length === 0 ? (
          <p className="text-sm text-muted-foreground">{t('overview.tokensEmpty')}</p>
        ) : (
          <ul className="divide-y divide-border">
            {tokens.items.map((token) => (
              <li
                key={token.id}
                className="flex items-center justify-between gap-3 py-2.5 first:pt-0 last:pb-0"
              >
                <div className="min-w-0">
                  <p className="truncate text-sm font-medium">{token.name || '—'}</p>
                  <code className="truncate text-xs text-muted-foreground">
                    {token.tokenPrefix ? `${token.tokenPrefix}…` : '—'}
                  </code>
                </div>
                <div className="flex shrink-0 flex-col items-end gap-1">
                  {token.status === 'ACTIVE' ? (
                    <StatusBadge tone="success">{t('tokens.statusActive')}</StatusBadge>
                  ) : (
                    <StatusBadge tone="danger">{t('tokens.statusRevoked')}</StatusBadge>
                  )}
                  <p className="text-xs text-muted-foreground">
                    {t('overview.expires')} {formatDate(token.expiresAt, locale)}
                  </p>
                </div>
              </li>
            ))}
          </ul>
        )}
      </CardContent>
    </Card>
  );
}
