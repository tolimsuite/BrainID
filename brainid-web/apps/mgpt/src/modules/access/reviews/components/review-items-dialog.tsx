import { CheckIcon, XIcon } from 'lucide-react';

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
  StatusBadge,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { AccessReview, AccessReviewItem } from '../../../../services/governance';
import { reviewDecisionTone } from '../model';

interface ReviewItemsDialogProps {
  review: AccessReview | null;
  items: AccessReviewItem[];
  loading: boolean;
  decidingId: string | null;
  onDecide: (item: AccessReviewItem, decision: 'APPROVE' | 'REVOKE') => void;
  onClose: () => void;
}

export function ReviewItemsDialog({
  review,
  items,
  loading,
  decidingId,
  onDecide,
  onClose
}: ReviewItemsDialogProps) {
  const { t } = useI18n();

  return (
    <Dialog open={Boolean(review)} onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-h-[85vh] overflow-y-auto sm:max-w-4xl">
        <DialogHeader>
          <DialogTitle>{review?.name ?? t('governance.reviews.items')}</DialogTitle>
          <DialogDescription>{t('governance.reviews.itemsDescription')}</DialogDescription>
        </DialogHeader>
        <Card className="overflow-hidden p-0">
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>{t('governance.reviews.columns.user')}</TableHead>
                <TableHead>{t('governance.reviews.columns.role')}</TableHead>
                <TableHead>{t('common.status')}</TableHead>
                <TableHead className="text-right">{t('common.actions')}</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {loading ? (
                Array.from({ length: 3 }).map((_, index) => (
                  <TableRow key={`review-item-${index}`}>
                    <TableCell colSpan={4}>
                      <Skeleton className="h-5 w-full" />
                    </TableCell>
                  </TableRow>
                ))
              ) : items.length === 0 ? (
                <TableRow>
                  <TableCell colSpan={4} className="py-8 text-center text-sm text-muted-foreground">
                    {t('common.empty')}
                  </TableCell>
                </TableRow>
              ) : (
                items.map((item) => (
                  <TableRow key={item.id}>
                    <TableCell>{item.displayName || item.username || item.userId}</TableCell>
                    <TableCell>{item.roleName || item.roleId}</TableCell>
                    <TableCell>
                      <StatusBadge tone={reviewDecisionTone(item.decision)}>
                        {item.decision}
                      </StatusBadge>
                    </TableCell>
                    <TableCell>
                      <div className="flex justify-end gap-1">
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon-sm"
                          aria-label={t('governance.reviews.approve')}
                          disabled={decidingId !== null}
                          onClick={() => onDecide(item, 'APPROVE')}
                        >
                          <CheckIcon className="size-4" />
                        </Button>
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon-sm"
                          className="text-destructive hover:text-destructive"
                          aria-label={t('governance.reviews.revoke')}
                          disabled={decidingId !== null}
                          onClick={() => onDecide(item, 'REVOKE')}
                        >
                          <XIcon className="size-4" />
                        </Button>
                      </div>
                    </TableCell>
                  </TableRow>
                ))
              )}
            </TableBody>
          </Table>
        </Card>
        <DialogFooter>
          <Button type="button" variant="outline" onClick={onClose}>
            {t('common.close')}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
