import {
  Button,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Textarea
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';

export function VerifyDialog({ result, onClose }: { result: unknown; onClose: () => void }) {
  const { t } = useI18n();

  return (
    <Dialog open={result !== null} onOpenChange={(open) => !open && onClose()}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{t('audit.events.verifyChain')}</DialogTitle>
          <DialogDescription>{t('audit.events.verifyDescription')}</DialogDescription>
        </DialogHeader>
        <Textarea
          readOnly
          rows={10}
          className="font-mono text-xs"
          value={result === null ? '' : JSON.stringify(result, null, 2)}
        />
        <DialogFooter>
          <Button type="button" variant="outline" onClick={onClose}>
            {t('common.close')}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
