import type { FormEvent } from 'react';

import {
  Button,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { FormState } from '../synchronizer-form';
import { BasicSection, ConnectionSection, RulesSection } from './synchronizer-form-sections';

type Option = { value: string; label: string };

type SynchronizerFormDialogProps = {
  open: boolean;
  editing: boolean;
  saving: boolean;
  detailLoading: boolean;
  form: FormState;
  sourceTypeItems: Option[];
  serviceItems: Option[];
  statusItems: Option[];
  onFieldChange<K extends keyof FormState>(key: K, value: FormState[K]): void;
  onSubmit(event: FormEvent<HTMLFormElement>): void;
  onCancel(): void;
  onOpenChange(open: boolean): void;
};

export function SynchronizerFormDialog({
  open,
  editing,
  saving,
  detailLoading,
  form,
  sourceTypeItems,
  serviceItems,
  statusItems,
  onFieldChange,
  onSubmit,
  onCancel,
  onOpenChange
}: SynchronizerFormDialogProps) {
  const { t } = useI18n();

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="flex max-h-[calc(100dvh-2rem)] flex-col gap-0 overflow-hidden p-0 sm:max-w-3xl">
        <DialogHeader className="border-b p-4 pr-12">
          <DialogTitle>
            {editing ? t('synchronizers.form.editTitle') : t('synchronizers.form.createTitle')}
          </DialogTitle>
          <DialogDescription>{t('synchronizers.form.description')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit} className="flex min-h-0 flex-1 flex-col">
          <div className="min-h-0 flex-1 space-y-6 overflow-y-auto overscroll-contain p-4">
            <BasicSection
              form={form}
              onFieldChange={onFieldChange}
              sourceTypeItems={sourceTypeItems}
              serviceItems={serviceItems}
              statusItems={statusItems}
            />
            <ConnectionSection
              form={form}
              onFieldChange={onFieldChange}
              detailLoading={detailLoading}
            />
            <RulesSection form={form} onFieldChange={onFieldChange} />
          </div>
          <DialogFooter className="mx-0 mb-0 rounded-none">
            <Button type="button" variant="outline" disabled={saving} onClick={onCancel}>
              {t('synchronizers.form.cancel')}
            </Button>
            <Button type="submit" disabled={saving || detailLoading}>
              {saving ? t('synchronizers.form.saving') : t('synchronizers.form.submit')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
