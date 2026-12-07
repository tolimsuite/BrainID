import {
  Button,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  toast
} from '@brainid/share-ui';
import { CopyIcon } from 'lucide-react';

import { useI18n } from '../../../i18n';
import type { IssuedUcToken } from '../../../utils/uc-api';

type TokenIssuedDialogProps = {
  token: IssuedUcToken | null;
  onClose: () => void;
};

export function TokenIssuedDialog({ token, onClose }: TokenIssuedDialogProps) {
  const { t } = useI18n();

  async function copyToken() {
    if (!token?.token) {
      return;
    }
    try {
      await navigator.clipboard.writeText(token.token);
      toast.success(t('tokens.copied'), { id: 'tokens-copy' });
    } catch {
      toast.error(t('tokens.copyFailed'), { id: 'tokens-copy' });
    }
  }

  return (
    <Dialog open={token !== null} onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="max-w-md">
        <DialogHeader>
          <DialogTitle>{t('tokens.issuedTitle')}</DialogTitle>
          <DialogDescription>{t('tokens.issuedWarning')}</DialogDescription>
        </DialogHeader>
        <div className="flex flex-col gap-2 sm:flex-row sm:items-center">
          <code className="min-w-0 flex-1 rounded-md border border-border bg-muted px-2 py-1.5 text-xs break-all">
            {token?.token}
          </code>
          <Button type="button" variant="outline" size="sm" onClick={() => void copyToken()}>
            <CopyIcon className="size-4" aria-hidden />
            {t('tokens.copyToken')}
          </Button>
        </div>
        <DialogFooter>
          <Button type="button" variant="brand" onClick={onClose}>
            {t('tokens.done')}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
