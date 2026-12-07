import {
  Button,
  Card,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Skeleton,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
  Textarea
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { AuditEvent, EventDelivery } from '../../../../services/audit';
import { formatDate } from '../../../../utils/date';

export function EventDetailDialog({
  event,
  deliveries,
  loading,
  onClose
}: {
  event: AuditEvent | null;
  deliveries: EventDelivery[];
  loading: boolean;
  onClose: () => void;
}) {
  const { t, locale } = useI18n();

  return (
    <Dialog open={Boolean(event)} onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-h-[85vh] overflow-y-auto sm:max-w-3xl">
        <DialogHeader>
          <DialogTitle>{event?.eventType ?? t('audit.events.detailTitle')}</DialogTitle>
          <DialogDescription>{event?.id}</DialogDescription>
        </DialogHeader>
        {loading ? (
          <Skeleton className="h-40 w-full" />
        ) : (
          <div className="space-y-3">
            <div className="grid gap-2 text-xs sm:grid-cols-2">
              <div>
                <span className="text-muted-foreground">
                  {t('audit.events.columns.aggregate')}:{' '}
                </span>
                {event?.aggregate} · {event?.aggregateId}
              </div>
              <div>
                <span className="text-muted-foreground">{t('audit.events.columns.actor')}: </span>
                {event?.actorName || event?.actorId || '—'}
              </div>
              <div>
                <span className="text-muted-foreground">
                  {t('audit.events.columns.occurredDate')}:{' '}
                </span>
                {formatDate(event?.occurredDate, locale)}
              </div>
              <div>
                <span className="text-muted-foreground">{t('audit.events.columns.hash')}: </span>
                <span className="font-mono">{event?.hash || '—'}</span>
              </div>
            </div>
            <Textarea
              readOnly
              rows={10}
              className="font-mono text-xs"
              value={event?.payload ?? ''}
            />
            <div>
              <p className="mb-2 text-sm font-medium">{t('audit.events.deliveries')}</p>
              <Card className="overflow-hidden p-0">
                <Table>
                  <TableHeader>
                    <TableRow>
                      <TableHead>{t('audit.events.columns.status')}</TableHead>
                      <TableHead>{t('audit.events.columns.attempts')}</TableHead>
                      <TableHead>{t('audit.events.columns.lastError')}</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {deliveries.length === 0 ? (
                      <TableRow>
                        <TableCell
                          colSpan={3}
                          className="py-6 text-center text-xs text-muted-foreground"
                        >
                          {t('common.empty')}
                        </TableCell>
                      </TableRow>
                    ) : (
                      deliveries.map((delivery) => (
                        <TableRow key={delivery.id}>
                          <TableCell>{delivery.status}</TableCell>
                          <TableCell>{delivery.attempts}</TableCell>
                          <TableCell className="text-xs text-muted-foreground">
                            {delivery.lastError || '—'}
                          </TableCell>
                        </TableRow>
                      ))
                    )}
                  </TableBody>
                </Table>
              </Card>
            </div>
          </div>
        )}
        <DialogFooter>
          <Button type="button" variant="outline" onClick={onClose}>
            {t('common.close')}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
