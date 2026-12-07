import { CopyIcon, DownloadIcon } from 'lucide-react';

import {
  Button,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle
} from '@brainid/share-ui';

import { useI18n } from '../../../i18n';

type MfaRecoveryDialogProps = {
  codes: string[] | null;
  onClose: () => void;
  onCopy: () => void;
  onDownload: () => void;
};

export function MfaRecoveryDialog({ codes, onClose, onCopy, onDownload }: MfaRecoveryDialogProps) {
  const { t } = useI18n();

  return (
    <Dialog open={codes !== null} onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="sm:max-w-md">
        <DialogHeader>
          <DialogTitle>{t('mfa.recoveryDialogTitle')}</DialogTitle>
          <DialogDescription>{t('mfa.recoveryDialogHint')}</DialogDescription>
        </DialogHeader>
        {codes ? (
          <ul
            aria-label={t('mfa.recovery')}
            className="grid grid-cols-2 gap-2 rounded-lg border border-border bg-muted/40 p-3"
          >
            {codes.map((code) => (
              <li key={code}>
                <code className="font-mono text-sm break-all">{code}</code>
              </li>
            ))}
          </ul>
        ) : null}
        <DialogFooter>
          <Button type="button" variant="outline" onClick={onCopy}>
            <CopyIcon className="size-4" aria-hidden />
            {t('mfa.copyRecovery')}
          </Button>
          <Button type="button" variant="brand" onClick={onDownload}>
            <DownloadIcon className="size-4" aria-hidden />
            {t('mfa.downloadRecovery')}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
