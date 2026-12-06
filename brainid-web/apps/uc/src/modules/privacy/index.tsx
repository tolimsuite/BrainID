import { useEffect, useState } from 'react';

import { DownloadIcon } from 'lucide-react';

import {
  Badge,
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  Skeleton,
  StatusBadge,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
  toast
} from '@brainid/share-ui';

import { ConfirmDialog } from '../../components/confirm-dialog';
import { UcShell } from '../../components/uc-shell';
import { useI18n } from '../../i18n';
import { formatDate } from '../../utils/date';
import { describeError } from '../../utils/errors';
import { ucApi, type PrivacyRequest, type PrivacyRequestType } from '../../utils/uc-api';

export function PrivacyPage() {
  const { t, locale } = useI18n();
  const [requests, setRequests] = useState<PrivacyRequest[] | null>(null);
  const [loadFailed, setLoadFailed] = useState(false);
  const [loadNonce, setLoadNonce] = useState(0);
  const [exporting, setExporting] = useState(false);
  const [creating, setCreating] = useState<PrivacyRequestType | null>(null);
  const [deleteOpen, setDeleteOpen] = useState(false);

  async function load() {
    try {
      setLoadFailed(false);
      const page = await ucApi.privacyRequests();
      setRequests(page.rows);
    } catch (error) {
      setLoadFailed(true);
      toast.error(describeError(error, t('privacy.loadFailed')), { id: 'privacy-load' });
    }
  }

  useEffect(() => {
    void load();
  }, [loadNonce, t]);

  async function exportData() {
    if (exporting) {
      return;
    }
    setExporting(true);
    try {
      const data = await ucApi.privacyExport();
      const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' });
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `brainid-privacy-export-${new Date().toISOString().slice(0, 10)}.json`;
      document.body.append(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
      toast.success(t('privacy.exported'), { id: 'privacy-export' });
    } catch (error) {
      toast.error(describeError(error, t('privacy.exportFailed')), { id: 'privacy-export' });
    } finally {
      setExporting(false);
    }
  }

  async function createRequest(type: PrivacyRequestType) {
    setDeleteOpen(false);
    if (creating) {
      return;
    }
    setCreating(type);
    try {
      await ucApi.createPrivacyRequest(type, type === 'DELETE');
      toast.success(t('privacy.requested'), { id: 'privacy-request' });
      await load();
    } catch (error) {
      toast.error(describeError(error, t('privacy.requestFailed')), {
        id: 'privacy-request'
      });
    } finally {
      setCreating(null);
    }
  }

  return (
    <UcShell>
      <div className="space-y-6">
        <Card>
          <CardHeader>
            <h1 className="font-heading text-2xl font-semibold">{t('privacy.title')}</h1>
            <CardDescription>{t('privacy.description')}</CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            <p className="text-sm text-muted-foreground">{t('privacy.exportDescription')}</p>
            <div className="flex flex-wrap gap-2">
              <Button
                type="button"
                variant="brand"
                disabled={exporting}
                onClick={() => void exportData()}
              >
                <DownloadIcon className="size-4" />
                {exporting ? t('privacy.exporting') : t('privacy.export')}
              </Button>
              <Button
                type="button"
                variant="outline"
                disabled={creating !== null}
                onClick={() => void createRequest('EXPORT')}
              >
                {t('privacy.requestExport')}
              </Button>
              <Button
                type="button"
                variant="destructive"
                disabled={creating !== null}
                onClick={() => setDeleteOpen(true)}
              >
                {t('privacy.requestDelete')}
              </Button>
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <h2 className="font-heading text-xl font-semibold">{t('privacy.requests')}</h2>
            <CardDescription>{t('privacy.requestsDescription')}</CardDescription>
          </CardHeader>
          <CardContent className="space-y-4">
            {loadFailed ? (
              <div
                role="alert"
                className="flex flex-col items-start gap-3 rounded-lg border border-destructive/30 bg-destructive/10 p-4 text-sm text-destructive sm:flex-row sm:items-center sm:justify-between"
              >
                <span>{t('privacy.loadFailed')}</span>
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => setLoadNonce((value) => value + 1)}
                >
                  {t('common.retry')}
                </Button>
              </div>
            ) : !requests ? (
              <Skeleton className="h-24 w-full" />
            ) : requests.length === 0 ? (
              <p className="text-sm text-muted-foreground">{t('privacy.empty')}</p>
            ) : (
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>{t('privacy.type')}</TableHead>
                    <TableHead>{t('privacy.status')}</TableHead>
                    <TableHead>{t('privacy.requestedDate')}</TableHead>
                    <TableHead>{t('privacy.completedDate')}</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {requests.map((request) => (
                    <TableRow key={request.id}>
                      <TableCell>
                        <Badge variant="secondary">
                          {request.type === 'DELETE'
                            ? t('privacy.typeDelete')
                            : t('privacy.typeExport')}
                        </Badge>
                      </TableCell>
                      <TableCell>
                        {request.status === 'COMPLETED' ? (
                          <StatusBadge tone="success">{t('privacy.statusCompleted')}</StatusBadge>
                        ) : (
                          <StatusBadge tone="warning">{t('privacy.statusPending')}</StatusBadge>
                        )}
                      </TableCell>
                      <TableCell className="text-xs text-muted-foreground">
                        {formatDate(request.requestedDate, locale)}
                      </TableCell>
                      <TableCell className="text-xs text-muted-foreground">
                        {formatDate(request.completedDate, locale)}
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            )}
          </CardContent>
        </Card>
      </div>

      <ConfirmDialog
        open={deleteOpen}
        title={t('privacy.requestDelete')}
        description={t('privacy.deleteConfirm')}
        confirmLabel={t('privacy.requestDelete')}
        cancelLabel={t('common.cancel')}
        destructive
        onConfirm={() => void createRequest('DELETE')}
        onOpenChange={setDeleteOpen}
      />
    </UcShell>
  );
}
