import { useState } from 'react';

import {
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  Skeleton
} from '@brainid/share-ui';
import { PlusIcon } from 'lucide-react';

import { ConfirmDialog } from '../../components/confirm-dialog';
import { Pagination } from '../../components/pagination';
import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import type { IssuedUcToken, UcToken } from '../../utils/uc-api';
import { TokenCreateDialog } from './components/token-create-dialog';
import { TokenFilterBar } from './components/token-filter-bar';
import { TokenIssuedDialog } from './components/token-issued-dialog';
import { TokenTable } from './components/token-table';
import { TokensLoadError } from './components/tokens-load-error';
import { useTokenList } from './hooks/use-token-list';

export function TokensPage() {
  const { t } = useI18n();
  const list = useTokenList();
  const [creating, setCreating] = useState(false);
  const [issued, setIssued] = useState<IssuedUcToken | null>(null);
  const [revoking, setRevoking] = useState<UcToken | null>(null);

  function confirmRevoke() {
    if (!revoking) {
      return;
    }
    const token = revoking;
    setRevoking(null);
    void list.revoke(token);
  }

  return (
    <UcShell>
      <Card>
        <CardHeader>
          <h1 className="font-heading text-2xl font-semibold">{t('tokens.title')}</h1>
          <CardDescription>{t('tokens.description')}</CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <TokenFilterBar
            query={list.queryDraft}
            status={list.filters.status}
            onQueryChange={list.setQueryDraft}
            onStatusChange={list.setStatus}
            onClear={list.clearFilters}
          />
          {list.loadFailed ? (
            <TokensLoadError message={t('tokens.loadFailed')} onRetry={list.retry} />
          ) : !list.tokens ? (
            <Skeleton
              className="h-24 w-full"
              role="status"
              aria-live="polite"
              aria-label={t('common.loading')}
            />
          ) : (
            <>
              {list.tokens.length === 0 ? (
                <p role="status" aria-live="polite" className="text-sm text-muted-foreground">
                  {t('tokens.empty')}
                </p>
              ) : (
                <TokenTable tokens={list.tokens} onRevoke={setRevoking} />
              )}
              <Pagination
                page={list.page}
                totalPages={list.totalPages}
                onPageChange={list.setPage}
              />
            </>
          )}
          <Button type="button" variant="brand" onClick={() => setCreating(true)}>
            <PlusIcon className="size-4" aria-hidden />
            {t('tokens.create')}
          </Button>
        </CardContent>
      </Card>

      <TokenCreateDialog
        open={creating}
        onOpenChange={setCreating}
        onCreated={(token) => {
          setIssued(token);
          void list.reload();
        }}
      />

      <TokenIssuedDialog token={issued} onClose={() => setIssued(null)} />

      <ConfirmDialog
        open={revoking !== null}
        title={t('tokens.revoke')}
        description={
          revoking
            ? t('tokens.revokeConfirm', {
                name: revoking.name ?? revoking.tokenPrefix ?? ''
              })
            : undefined
        }
        confirmLabel={t('tokens.revoke')}
        cancelLabel={t('common.cancel')}
        destructive
        onConfirm={confirmRevoke}
        onOpenChange={(open) => !open && setRevoking(null)}
      />
    </UcShell>
  );
}
