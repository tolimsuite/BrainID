import type { AccessView } from '@brainid/api-client';
import {
  Button,
  Checkbox,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Skeleton
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';

type AddAccessDialogProps = {
  open: boolean;
  subjectLabel: string;
  rows: AccessView[];
  selected: Set<string>;
  loading: boolean;
  adding: boolean;
  onOpenChange(open: boolean): void;
  onToggle(appId: string, checked: boolean): void;
  onToggleAll(checked: boolean): void;
  onConfirm(): void;
};

export function AddAccessDialog({
  open,
  subjectLabel,
  rows,
  selected,
  loading,
  adding,
  onOpenChange,
  onToggle,
  onToggleAll,
  onConfirm
}: AddAccessDialogProps) {
  const { t } = useI18n();

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-xl">
        <DialogHeader>
          <DialogTitle>{t('accessControl.addDialog.title')}</DialogTitle>
          <DialogDescription>
            {t('accessControl.addDialog.description', { subject: subjectLabel })}
          </DialogDescription>
        </DialogHeader>
        <div className="max-h-80 space-y-2 overflow-y-auto">
          {loading ? (
            <Skeleton className="h-24 w-full" />
          ) : rows.length === 0 ? (
            <p className="text-sm text-muted-foreground">{t('accessControl.addDialog.empty')}</p>
          ) : (
            <>
              <label className="flex items-center gap-2 border-b border-border pb-2 text-sm">
                <Checkbox
                  checked={selected.size === rows.length}
                  onCheckedChange={(checked) => onToggleAll(checked === true)}
                />
                {t('accessControl.addDialog.selectAll')}
              </label>
              {rows.map((row) => (
                <label
                  key={row.appId}
                  className="flex items-center gap-2 rounded-md px-1 py-1.5 text-sm hover:bg-muted/50"
                >
                  <Checkbox
                    checked={row.appId ? selected.has(row.appId) : false}
                    onCheckedChange={(checked) =>
                      row.appId && onToggle(row.appId, checked === true)
                    }
                  />
                  <span className="min-w-0 truncate">{row.appName || row.appId}</span>
                  <span className="ml-auto font-mono text-xs text-muted-foreground">
                    {row.appId}
                  </span>
                </label>
              ))}
            </>
          )}
        </div>
        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            {t('accessControl.addDialog.cancel')}
          </Button>
          <Button
            type="button"
            variant="brand"
            disabled={adding || selected.size === 0}
            onClick={onConfirm}
          >
            {adding ? t('accessControl.addDialog.adding') : t('accessControl.addDialog.confirm')}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
