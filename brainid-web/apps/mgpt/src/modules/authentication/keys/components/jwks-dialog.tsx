import {
  Button,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
  Textarea
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { KEY_PURPOSES } from '../model';

interface JwksDialogProps {
  open: boolean;
  purpose: string;
  content: string;
  loading: boolean;
  onOpenChange: (open: boolean) => void;
  onPurposeChange: (purpose: string) => void;
  onRefresh: () => void;
  onClose: () => void;
}

export function JwksDialog({
  open,
  purpose,
  content,
  loading,
  onOpenChange,
  onPurposeChange,
  onRefresh,
  onClose
}: JwksDialogProps) {
  const { t } = useI18n();

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle>{t('signingKeys.jwksTitle')}</DialogTitle>
          <DialogDescription>{t('signingKeys.jwksDescription')}</DialogDescription>
        </DialogHeader>
        <div className="space-y-3">
          <Select
            value={purpose}
            onValueChange={(value) => onPurposeChange(String(value ?? 'oauth'))}
            items={KEY_PURPOSES.map((purpose) => ({ value: purpose, label: purpose }))}
          >
            <SelectTrigger className="w-full">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {KEY_PURPOSES.map((purpose) => (
                <SelectItem key={purpose} value={purpose}>
                  {purpose}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
          <Textarea
            value={loading ? t('common.loading') : content}
            readOnly
            rows={14}
            className="font-mono text-xs"
          />
        </div>
        <DialogFooter>
          <Button type="button" variant="outline" onClick={onClose}>
            {t('common.close')}
          </Button>
          <Button type="button" onClick={onRefresh} disabled={loading}>
            {loading ? t('common.loading') : t('common.refresh')}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
