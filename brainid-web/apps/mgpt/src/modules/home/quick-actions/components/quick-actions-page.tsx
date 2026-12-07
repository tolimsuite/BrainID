import { useState } from 'react';

import { PlusIcon, RefreshCwIcon, SparklesIcon } from 'lucide-react';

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
  Skeleton
} from '@brainid/share-ui';

import { useGsapReveal } from '../../../../hooks/use-gsap-reveal';
import { useI18n } from '../../../../i18n';
import type { QuickAction, QuickActionInput } from '../../../../services/quick-actions';
import { useQuickActions } from '../hooks/use-quick-actions';
import { ActionCard } from './action-card';
import { QuickActionDialog } from './quick-action-dialog';

export function QuickActionsPage() {
  const { t } = useI18n();
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, scale: 0.99 });
  const { rows, loading, failed, saving, reload, create, update, remove, addPresets, move } =
    useQuickActions();
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<QuickAction | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<QuickAction | null>(null);

  function openCreate() {
    setEditing(null);
    setDialogOpen(true);
  }

  function openEdit(action: QuickAction) {
    setEditing(action);
    setDialogOpen(true);
  }

  async function submit(input: QuickActionInput): Promise<boolean> {
    return editing ? update(editing.id, input) : create(input);
  }

  async function confirmDelete() {
    if (!deleteTarget) {
      return;
    }
    await remove(deleteTarget);
    setDeleteTarget(null);
  }

  return (
    <div ref={scope} className="space-y-6">
      <header className="flex flex-wrap items-end justify-between gap-3">
        <h1 className="font-heading text-2xl font-semibold">{t('quickActions.title')}</h1>
        <div className="flex flex-wrap items-center gap-2">
          <Button type="button" variant="outline" size="sm" onClick={reload} disabled={saving}>
            <RefreshCwIcon className="size-3.5" />
            {t('common.refresh')}
          </Button>
          <Button type="button" size="sm" onClick={openCreate}>
            <PlusIcon className="size-3.5" />
            {t('quickActions.new')}
          </Button>
        </div>
      </header>

      {loading ? (
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {Array.from({ length: 6 }).map((_, index) => (
            <Skeleton key={index} className="h-44 rounded-xl" />
          ))}
        </div>
      ) : failed ? (
        <Card className="flex min-h-48 flex-col items-center justify-center gap-3 text-sm text-muted-foreground">
          <p>{t('quickActions.loadFailed')}</p>
          <Button type="button" variant="outline" size="sm" onClick={reload}>
            {t('common.retry')}
          </Button>
        </Card>
      ) : rows.length === 0 ? (
        <Card className="flex min-h-64 flex-col items-center justify-center gap-4 px-6 text-center">
          <span className="grid size-14 place-items-center rounded-2xl bg-brand-soft text-brand">
            <SparklesIcon className="size-6" />
          </span>
          <div className="space-y-1">
            <p className="font-medium">{t('quickActions.emptyTitle')}</p>
            <p className="max-w-md text-sm text-muted-foreground">
              {t('quickActions.emptyDescription')}
            </p>
          </div>
          <div className="flex flex-wrap justify-center gap-2">
            <Button type="button" variant="outline" onClick={addPresets} disabled={saving}>
              <SparklesIcon className="size-4" />
              {saving ? t('common.saving') : t('quickActions.addPresets')}
            </Button>
            <Button type="button" onClick={openCreate}>
              <PlusIcon className="size-4" />
              {t('quickActions.new')}
            </Button>
          </div>
        </Card>
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {rows.map((action, index) => (
            <ActionCard
              key={action.id}
              action={action}
              busy={saving}
              canMoveUp={index > 0}
              canMoveDown={index < rows.length - 1}
              onEdit={() => openEdit(action)}
              onDelete={() => setDeleteTarget(action)}
              onMoveUp={() => void move(action, -1)}
              onMoveDown={() => void move(action, 1)}
            />
          ))}
        </div>
      )}

      <QuickActionDialog
        open={dialogOpen}
        action={editing}
        saving={saving}
        onOpenChange={(open) => {
          if (!saving) {
            setDialogOpen(open);
          }
        }}
        onSubmit={submit}
      />

      <AlertDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => {
          if (!open && !saving) {
            setDeleteTarget(null);
          }
        }}
      >
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{t('quickActions.deleteTitle')}</AlertDialogTitle>
            <AlertDialogDescription>
              {t('quickActions.deleteDescription', { label: deleteTarget?.label ?? '' })}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={saving}>{t('common.cancel')}</AlertDialogCancel>
            <AlertDialogAction
              disabled={saving}
              onClick={(event) => {
                event.preventDefault();
                void confirmDelete();
              }}
            >
              {saving ? t('common.deleting') : t('common.delete')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
