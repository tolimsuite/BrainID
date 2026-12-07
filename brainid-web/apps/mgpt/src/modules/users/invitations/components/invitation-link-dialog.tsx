import { useEffect, useState } from 'react';

import { CheckIcon, CopyIcon } from 'lucide-react';

import {
  Button,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Input,
  toast
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { InvitationCreated } from '../../../../services/lifecycle';
import { buildInvitationUrl } from '../../../../utils/invitation';

type InvitationLinkDialogProps = {
  created: InvitationCreated | null;
  onOpenChange(open: boolean): void;
};

export function InvitationLinkDialog({ created, onOpenChange }: InvitationLinkDialogProps) {
  const { t } = useI18n();
  const [copied, setCopied] = useState(false);
  const link = created?.token ? buildInvitationUrl(created.token) : '';

  useEffect(() => {
    setCopied(false);
  }, [created]);

  async function copyLink() {
    if (!link) {
      return;
    }
    try {
      await navigator.clipboard.writeText(link);
      setCopied(true);
      toast.success(t('lifecycle.invitations.copied'), { id: 'invitation-copy' });
    } catch {
      toast.error(t('lifecycle.invitations.copyFailed'), { id: 'invitation-copy' });
    }
  }

  return (
    <Dialog open={Boolean(created)} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-xl">
        <DialogHeader>
          <DialogTitle>{t('lifecycle.invitations.linkTitle')}</DialogTitle>
          <DialogDescription>
            {t('lifecycle.invitations.linkDescription', {
              email: created?.email ?? ''
            })}
          </DialogDescription>
        </DialogHeader>
        <div className="flex items-center gap-2">
          <Input
            value={link}
            readOnly
            className="font-mono text-xs"
            onFocus={(event) => event.target.select()}
          />
          <Button type="button" variant="outline" size="sm" onClick={() => void copyLink()}>
            {copied ? <CheckIcon className="size-3.5" /> : <CopyIcon className="size-3.5" />}
            {copied
              ? t('lifecycle.invitations.copiedAction')
              : t('lifecycle.invitations.copyAction')}
          </Button>
        </div>
        <p className="text-xs text-muted-foreground">{t('lifecycle.invitations.linkHint')}</p>
        <DialogFooter>
          <Button type="button" onClick={() => onOpenChange(false)}>
            {t('common.close')}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
