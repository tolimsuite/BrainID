import type { FormEvent } from 'react';

import type { SocialProvider } from '@brainid/api-client';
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
import type { FormState } from '../model';
import { SocialProviderFormFields } from './social-provider-form-fields';

type SocialProviderFormDialogProps = {
  open: boolean;
  editing: SocialProvider | null;
  form: FormState;
  saving: boolean;
  detailLoading: boolean;
  onOpenChange(open: boolean): void;
  onFieldChange: <K extends keyof FormState>(key: K, value: FormState[K]) => void;
  onSubmit(event: FormEvent<HTMLFormElement>): void;
  onCancel(): void;
};

export function SocialProviderFormDialog({
  open,
  editing,
  form,
  saving,
  detailLoading,
  onOpenChange,
  onFieldChange,
  onSubmit,
  onCancel
}: SocialProviderFormDialogProps) {
  const { t } = useI18n();

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="flex max-h-[calc(100dvh-2rem)] flex-col gap-0 overflow-hidden p-0 sm:max-w-2xl">
        <DialogHeader className="border-b p-4 pr-12">
          <DialogTitle>
            {editing ? t('socialServices.form.editTitle') : t('socialServices.form.createTitle')}
          </DialogTitle>
          <DialogDescription>{t('socialServices.form.description')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit} className="flex min-h-0 flex-1 flex-col">
          <SocialProviderFormFields
            form={form}
            detailLoading={detailLoading}
            onFieldChange={onFieldChange}
          />
          <DialogFooter className="mx-0 mb-0 rounded-none">
            <Button type="button" variant="outline" disabled={saving} onClick={onCancel}>
              {t('socialServices.form.cancel')}
            </Button>
            <Button type="submit" disabled={saving || detailLoading}>
              {saving ? t('socialServices.form.saving') : t('socialServices.form.submit')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
