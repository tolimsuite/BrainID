import { Link } from '@tanstack/react-router';

import {
  ArrowUpRightIcon,
  ChevronDownIcon,
  ChevronUpIcon,
  PencilIcon,
  Trash2Icon
} from 'lucide-react';

import { Button, Card } from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { QuickAction } from '../../../../services/quick-actions';
import { quickActionIcon } from '../model';

type ActionCardProps = {
  action: QuickAction;
  busy: boolean;
  canMoveUp: boolean;
  canMoveDown: boolean;
  onEdit: () => void;
  onDelete: () => void;
  onMoveUp: () => void;
  onMoveDown: () => void;
};

export function ActionCard({
  action,
  busy,
  canMoveUp,
  canMoveDown,
  onEdit,
  onDelete,
  onMoveUp,
  onMoveDown
}: ActionCardProps) {
  const { t } = useI18n();
  const Icon = quickActionIcon(action.icon);
  const [targetPath, targetHash] = action.target.split('#');

  const openButton =
    action.type === 'EXTERNAL' ? (
      <Button
        type="button"
        variant="outline"
        size="sm"
        render={<a href={action.target} target="_blank" rel="noreferrer" />}
      >
        {t('quickActions.open')}
        <ArrowUpRightIcon className="size-3.5" />
      </Button>
    ) : (
      <Button
        type="button"
        variant="outline"
        size="sm"
        render={<Link to={targetPath as never} hash={targetHash} />}
      >
        {t('quickActions.open')}
        <ArrowUpRightIcon className="size-3.5" />
      </Button>
    );

  return (
    <Card className="flex flex-col gap-4 p-5">
      <div className="flex items-start gap-3">
        <span className="grid size-10 shrink-0 place-items-center rounded-xl bg-brand-soft text-brand">
          <Icon className="size-5" />
        </span>
        <div className="min-w-0 space-y-1">
          <p className="font-medium">{action.label}</p>
          {action.description ? (
            <p className="line-clamp-2 text-xs text-muted-foreground">{action.description}</p>
          ) : null}
        </div>
      </div>

      <div className="mt-auto flex flex-wrap items-center justify-between gap-2">
        {openButton}
        <div className="flex items-center gap-1">
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            aria-label={t('quickActions.moveUp')}
            disabled={busy || !canMoveUp}
            onClick={onMoveUp}
          >
            <ChevronUpIcon className="size-4" />
          </Button>
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            aria-label={t('quickActions.moveDown')}
            disabled={busy || !canMoveDown}
            onClick={onMoveDown}
          >
            <ChevronDownIcon className="size-4" />
          </Button>
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            aria-label={t('common.edit')}
            disabled={busy}
            onClick={onEdit}
          >
            <PencilIcon className="size-4" />
          </Button>
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            className="text-destructive hover:text-destructive"
            aria-label={t('common.delete')}
            disabled={busy}
            onClick={onDelete}
          >
            <Trash2Icon className="size-4" />
          </Button>
        </div>
      </div>
    </Card>
  );
}
