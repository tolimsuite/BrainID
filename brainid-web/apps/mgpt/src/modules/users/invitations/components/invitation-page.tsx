import { PlusIcon, RefreshCwIcon, SearchIcon } from 'lucide-react';

import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  Button,
  Card,
  Input,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue
} from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useI18n } from '../../../../i18n';
import { useInvitations } from '../hooks/use-invitations';
import { InvitationCreateDialog } from './invitation-create-dialog';
import { InvitationLinkDialog } from './invitation-link-dialog';
import { InvitationsTable } from './invitations-table';

export function InvitationPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const invitations = useInvitations();

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('lifecycle.invitations.title')}</h1>
        <div className="flex items-center gap-2">
          <Button type="button" variant="outline" size="sm" onClick={invitations.reload}>
            <RefreshCwIcon className="size-3.5" />
            {t('lifecycle.invitations.refresh')}
          </Button>
          <Button type="button" size="sm" onClick={() => invitations.setCreateOpen(true)}>
            <PlusIcon className="size-3.5" />
            {t('lifecycle.invitations.createAction')}
          </Button>
        </div>
      </header>

      <Card className="gap-0 overflow-hidden p-0">
        <div className="flex flex-wrap items-center gap-2 border-b p-3">
          <form
            className="flex flex-1 items-center gap-2"
            onSubmit={(event) => {
              event.preventDefault();
              invitations.submitSearch();
            }}
          >
            <Input
              value={invitations.emailInput}
              className="h-8 max-w-xs"
              placeholder={t('lifecycle.invitations.searchPlaceholder')}
              onChange={(event) => invitations.setEmailInput(event.target.value)}
            />
            <Button type="submit" variant="outline" size="sm">
              <SearchIcon className="size-3.5" />
              {t('common.search')}
            </Button>
          </form>
          <Select
            value={invitations.statusFilter}
            onValueChange={(value) => {
              if (value !== null) {
                invitations.changeStatus(String(value));
              }
            }}
            items={invitations.statusItems}
          >
            <SelectTrigger size="sm" className="w-36">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {invitations.statusItems.map((item) => (
                <SelectItem key={item.value} value={item.value}>
                  {item.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </div>

        <InvitationsTable
          rows={invitations.rows}
          loading={invitations.loading}
          failed={invitations.failed}
          page={invitations.page}
          pageSize={invitations.pageSize}
          total={invitations.total}
          totalPage={invitations.totalPage}
          onRetry={invitations.reload}
          onRevoke={invitations.setRevokeTarget}
          onPrevious={() => invitations.setPage((current) => Math.max(1, current - 1))}
          onNext={() => invitations.setPage((current) => current + 1)}
          onPageSizeChange={invitations.changePageSize}
        />
      </Card>

      <InvitationCreateDialog
        open={invitations.createOpen}
        creating={invitations.creating}
        organizationOptions={invitations.organizationOptions}
        onOpenChange={invitations.setCreateOpen}
        onSubmit={invitations.submitCreate}
      />

      <InvitationLinkDialog
        created={invitations.created}
        onOpenChange={(open) => {
          if (!open) {
            invitations.setCreated(null);
          }
        }}
      />

      <AlertDialog
        open={Boolean(invitations.revokeTarget)}
        onOpenChange={(open) => {
          if (!open && !invitations.revoking) {
            invitations.setRevokeTarget(null);
          }
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{t('lifecycle.invitations.revokeTitle')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('lifecycle.invitations.revokeDescription', {
                email: invitations.revokeTarget?.email ?? ''
              })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={invitations.revoking}>
              {t('common.cancel')}
            </AlertDialogCancel>
            <AlertDialogAction
              disabled={invitations.revoking}
              onClick={(event) => {
                event.preventDefault();
                void invitations.confirmRevoke();
              }}
            >
              {invitations.revoking ? t('common.saving') : t('lifecycle.invitations.revokeAction')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
