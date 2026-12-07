import { Trash2Icon } from 'lucide-react';

import {
  Button,
  Card,
  Skeleton,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { SyncCheckpoint } from '../../../../services/sync-admin';
import { formatDate } from '../../../../utils/date';

interface CheckpointsTabProps {
  checkpoints: SyncCheckpoint[];
  loading: boolean;
  onDelete: (checkpoint: SyncCheckpoint) => void;
}

export function CheckpointsTab({ checkpoints, loading, onDelete }: CheckpointsTabProps) {
  const { t, locale } = useI18n();

  return (
    <Card className="overflow-hidden p-0">
      <Table>
        <TableHeader>
          <TableRow>
            <TableHead>{t('syncAdmin.checkpoints.columns.resource')}</TableHead>
            <TableHead>{t('syncAdmin.checkpoints.columns.lastValue')}</TableHead>
            <TableHead>{t('syncAdmin.checkpoints.columns.updateDate')}</TableHead>
            <TableHead className="text-right">{t('common.actions')}</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {loading ? (
            <TableRow>
              <TableCell colSpan={4}>
                <Skeleton className="h-5 w-full" />
              </TableCell>
            </TableRow>
          ) : checkpoints.length === 0 ? (
            <TableRow>
              <TableCell colSpan={4} className="py-8 text-center text-sm text-muted-foreground">
                {t('common.empty')}
              </TableCell>
            </TableRow>
          ) : (
            checkpoints.map((checkpoint) => (
              <TableRow key={checkpoint.id}>
                <TableCell>{checkpoint.resource}</TableCell>
                <TableCell className="font-mono text-xs">{checkpoint.lastValue || '—'}</TableCell>
                <TableCell className="text-xs text-muted-foreground">
                  {formatDate(checkpoint.updateDate, locale)}
                </TableCell>
                <TableCell className="text-right">
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon-sm"
                    aria-label={t('common.delete')}
                    onClick={() => onDelete(checkpoint)}
                  >
                    <Trash2Icon className="size-4" />
                  </Button>
                </TableCell>
              </TableRow>
            ))
          )}
        </TableBody>
      </Table>
    </Card>
  );
}
