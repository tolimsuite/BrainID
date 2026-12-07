import { useState, type FormEvent } from 'react';

import type { UserView } from '@brainid/api-client';
import { toast } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { impersonateUser } from '../../../../services/users';
import { describeError } from '../../../../utils/errors';
import { ImpersonateUserDialog, ImpersonationConfirmDialog } from './impersonation-dialogs';

const DEFAULT_TTL = '60';

type UserImpersonationDialogsProps = {
  target: UserView | null;
  onClose(): void;
};

export function UserImpersonationDialogs({ target, onClose }: UserImpersonationDialogsProps) {
  const { t } = useI18n();
  const [activeId, setActiveId] = useState<string | null>(null);
  const [reason, setReason] = useState('');
  const [ttl, setTtl] = useState(DEFAULT_TTL);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [impersonating, setImpersonating] = useState(false);

  if (activeId !== (target?.id ?? null)) {
    setActiveId(target?.id ?? null);
    setReason('');
    setTtl(DEFAULT_TTL);
    setConfirmOpen(false);
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!reason.trim()) {
      toast.error(t('users.impersonation.reasonRequired'), { id: 'user-impersonate' });
      return;
    }
    const seconds = ttl.trim() ? Number(ttl) : 60;
    if (!Number.isInteger(seconds) || seconds < 10 || seconds > 300) {
      toast.error(t('users.impersonation.ttlInvalid'), { id: 'user-impersonate' });
      return;
    }
    setConfirmOpen(true);
  }

  async function handleConfirm() {
    if (!target?.id || impersonating) {
      return;
    }
    const trimmedReason = reason.trim();
    const seconds = ttl.trim() ? Number(ttl) : 60;
    setImpersonating(true);
    try {
      const ticket = await impersonateUser(target.id, {
        reason: trimmedReason,
        ttlSeconds: seconds
      });
      const url = `/impersonate?ticket=${encodeURIComponent(ticket.ticket)}`;
      const opened = window.open(url, '_blank');
      if (opened) {
        opened.opener = null;
      }
      toast.success(t('users.impersonation.issued'), {
        id: 'user-impersonate',
        description: t('users.impersonation.issuedDescription')
      });
      setConfirmOpen(false);
      onClose();
      if (!opened) {
        toast.warning(t('users.impersonation.popupBlocked'), {
          id: 'user-impersonate-popup',
          duration: 10000,
          action: {
            label: t('users.impersonation.openWindow'),
            onClick: () => {
              window.open(url, '_blank');
            }
          }
        });
      }
    } catch (error) {
      toast.error(describeError(error, t('users.impersonation.failed')), {
        id: 'user-impersonate'
      });
    } finally {
      setImpersonating(false);
    }
  }

  return (
    <>
      <ImpersonateUserDialog
        open={Boolean(target)}
        target={target}
        reason={reason}
        ttl={ttl}
        pending={impersonating}
        onReasonChange={setReason}
        onTtlChange={setTtl}
        onSubmit={handleSubmit}
        onCancel={onClose}
        onOpenChange={(open) => {
          if (!open && !impersonating) {
            setConfirmOpen(false);
            onClose();
          }
        }}
      />

      <ImpersonationConfirmDialog
        open={confirmOpen}
        target={target}
        reason={reason}
        pending={impersonating}
        onOpenChange={(open) => {
          if (!open && !impersonating) {
            setConfirmOpen(false);
          }
        }}
        onConfirm={() => void handleConfirm()}
      />
    </>
  );
}
