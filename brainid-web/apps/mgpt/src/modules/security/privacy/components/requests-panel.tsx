import { useState } from 'react';

import { EyeIcon, PlayIcon } from 'lucide-react';

import {
  Button,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  StatusBadge,
  Textarea,
  toast
} from '@brainid/share-ui';

import { CrudPage } from '../../../../components/crud-page';
import { useI18n } from '../../../../i18n';
import {
  executeGdprRequest,
  fetchGdprRequest,
  fetchGdprRequests,
  type GdprRequest
} from '../../../../services/privacy';
import { formatDate } from '../../../../utils/date';
import { describeError } from '../../../../utils/errors';

export function RequestsPanel() {
  const { t, locale } = useI18n();
  const [refreshKey, setRefreshKey] = useState(0);
  const [detail, setDetail] = useState<GdprRequest | null>(null);
  const [executingId, setExecutingId] = useState<string | null>(null);

  async function openDetail(row: GdprRequest) {
    try {
      setDetail(await fetchGdprRequest(row.id));
    } catch (error) {
      toast.error(describeError(error, t('common.loadFailed')), { id: 'gdpr-detail' });
    }
  }

  async function execute(row: GdprRequest) {
    if (executingId) {
      return;
    }
    setExecutingId(row.id);
    try {
      await executeGdprRequest(row.id);
      toast.success(t('privacy.executed'), { id: 'gdpr-execute' });
      setRefreshKey((value) => value + 1);
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), { id: 'gdpr-execute' });
    } finally {
      setExecutingId(null);
    }
  }

  return (
    <>
      <CrudPage<GdprRequest>
        idPrefix="gdpr"
        refreshKey={refreshKey}
        title={t('privacy.requestsTitle')}
        description={t('privacy.requestsDescription')}
        columns={[
          {
            key: 'username',
            label: t('privacy.columns.user'),
            render: (row) => row.username || row.userId
          },
          {
            key: 'type',
            label: t('privacy.columns.type'),
            render: (row) => <StatusBadge tone="info">{row.type}</StatusBadge>
          },
          {
            key: 'status',
            label: t('common.status'),
            render: (row) => (
              <StatusBadge
                tone={
                  row.status === 'COMPLETED'
                    ? 'success'
                    : row.status === 'FAILED'
                      ? 'danger'
                      : 'warning'
                }
              >
                {row.status}
              </StatusBadge>
            )
          },
          {
            key: 'requestedDate',
            label: t('privacy.columns.requestedDate'),
            render: (row) => formatDate(row.requestedDate, locale)
          },
          {
            key: 'completedDate',
            label: t('privacy.columns.completedDate'),
            render: (row) => formatDate(row.completedDate, locale)
          }
        ]}
        fetchPage={(page, size) => fetchGdprRequests(page, size)}
        rowKey={(row) => row.id}
        extraRowActions={(row) => (
          <>
            <Button
              type="button"
              variant="ghost"
              size="icon-sm"
              aria-label={t('common.view')}
              onClick={() => void openDetail(row)}
            >
              <EyeIcon className="size-4" />
            </Button>
            {row.status !== 'COMPLETED' ? (
              <Button
                type="button"
                variant="ghost"
                size="icon-sm"
                aria-label={t('privacy.execute')}
                disabled={executingId !== null}
                onClick={() => void execute(row)}
              >
                <PlayIcon className="size-4" />
              </Button>
            ) : null}
          </>
        )}
      />

      <Dialog open={Boolean(detail)} onOpenChange={(open) => !open && setDetail(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{t('privacy.detailTitle')}</DialogTitle>
            <DialogDescription>{detail?.id}</DialogDescription>
          </DialogHeader>
          <div className="space-y-2 text-sm">
            <p>
              <span className="text-muted-foreground">{t('privacy.columns.user')}: </span>
              {detail?.username || detail?.userId}
            </p>
            <p>
              <span className="text-muted-foreground">{t('privacy.columns.type')}: </span>
              {detail?.type}
            </p>
            <p>
              <span className="text-muted-foreground">{t('common.status')}: </span>
              {detail?.status}
            </p>
            <Textarea
              readOnly
              rows={8}
              className="font-mono text-xs"
              value={detail?.detail ?? ''}
            />
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => setDetail(null)}>
              {t('common.close')}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </>
  );
}
