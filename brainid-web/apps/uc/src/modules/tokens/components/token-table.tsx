import {
  Badge,
  Button,
  StatusBadge,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow
} from '@brainid/share-ui';
import { Trash2Icon } from 'lucide-react';

import { useI18n } from '../../../i18n';
import { formatDate } from '../../../utils/date';
import type { UcToken } from '../../../utils/uc-api';

type TokenTableProps = {
  tokens: UcToken[];
  onRevoke: (token: UcToken) => void;
};

export function TokenTable({ tokens, onRevoke }: TokenTableProps) {
  const { t, locale } = useI18n();

  return (
    <Table aria-label={t('tokens.title')}>
      <TableHeader>
        <TableRow>
          <TableHead>{t('tokens.name')}</TableHead>
          <TableHead>{t('tokens.scopes')}</TableHead>
          <TableHead>{t('tokens.status')}</TableHead>
          <TableHead>{t('tokens.expiresAt')}</TableHead>
          <TableHead>{t('tokens.lastUsed')}</TableHead>
          <TableHead>{t('tokens.createdAt')}</TableHead>
          <TableHead className="text-right">{t('tokens.actions')}</TableHead>
        </TableRow>
      </TableHeader>
      <TableBody>
        {tokens.map((token) => (
          <TableRow key={token.id}>
            <TableCell>
              <p className="font-medium">{token.name || '—'}</p>
              <code className="text-xs text-muted-foreground">
                {token.tokenPrefix ? `${token.tokenPrefix}…` : '—'}
              </code>
            </TableCell>
            <TableCell>
              <div className="flex max-w-56 flex-wrap gap-1">
                {(token.scopes ?? []).length === 0 ? (
                  <span className="text-xs text-muted-foreground">—</span>
                ) : (
                  (token.scopes ?? []).map((scope) => (
                    <Badge key={scope} variant="secondary">
                      {scope}
                    </Badge>
                  ))
                )}
              </div>
            </TableCell>
            <TableCell>
              {token.status === 'ACTIVE' ? (
                <StatusBadge tone="success">{t('tokens.statusActive')}</StatusBadge>
              ) : (
                <StatusBadge tone="danger">{t('tokens.statusRevoked')}</StatusBadge>
              )}
            </TableCell>
            <TableCell className="text-xs text-muted-foreground">
              {formatDate(token.expiresAt, locale)}
            </TableCell>
            <TableCell className="text-xs text-muted-foreground">
              {formatDate(token.lastUsed, locale)}
            </TableCell>
            <TableCell className="text-xs text-muted-foreground">
              {formatDate(token.createdDate, locale)}
            </TableCell>
            <TableCell className="text-right">
              <Button
                type="button"
                variant="ghost"
                size="sm"
                className="text-destructive hover:text-destructive"
                aria-label={t('tokens.revoke')}
                disabled={token.status !== 'ACTIVE'}
                onClick={() => onRevoke(token)}
              >
                <Trash2Icon className="size-4" aria-hidden />
                {t('tokens.revoke')}
              </Button>
            </TableCell>
          </TableRow>
        ))}
      </TableBody>
    </Table>
  );
}
