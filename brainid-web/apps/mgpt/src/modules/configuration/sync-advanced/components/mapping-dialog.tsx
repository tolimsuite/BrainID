import type { FormEvent } from 'react';

import {
  Button,
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Field,
  FieldGroup,
  FieldLabel,
  Input,
  Textarea
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { SyncMapping } from '../../../../services/sync-admin';
import { MAPPING_FIELDS } from '../model';

interface MappingDialogProps {
  draft: SyncMapping | null;
  saving: boolean;
  onSubmit: (event: FormEvent<HTMLFormElement>) => void;
  onChange: (patch: Partial<SyncMapping>) => void;
  onClose: () => void;
}

export function MappingDialog({ draft, saving, onSubmit, onChange, onClose }: MappingDialogProps) {
  const { t } = useI18n();

  return (
    <Dialog open={Boolean(draft)} onOpenChange={(open) => !saving && !open && onClose()}>
      <DialogContent className="sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle>{t('syncAdmin.mappings.formTitle')}</DialogTitle>
        </DialogHeader>
        <form onSubmit={onSubmit}>
          <FieldGroup className="grid gap-4 sm:grid-cols-2">
            {MAPPING_FIELDS.map(([key, labelKey]) => (
              <Field key={key}>
                <FieldLabel htmlFor={`mapping-${key}`}>{t(labelKey)}</FieldLabel>
                <Input
                  id={`mapping-${key}`}
                  value={String(draft?.[key] ?? '')}
                  onChange={(event) => onChange({ [key]: event.target.value })}
                  required={key === 'name'}
                />
              </Field>
            ))}
            <Field className="sm:col-span-2">
              <FieldLabel htmlFor="mapping-description">{t('common.description')}</FieldLabel>
              <Textarea
                id="mapping-description"
                value={draft?.description ?? ''}
                onChange={(event) => onChange({ description: event.target.value })}
                rows={3}
              />
            </Field>
          </FieldGroup>
          <DialogFooter className="mt-6">
            <Button type="button" variant="outline" disabled={saving} onClick={onClose}>
              {t('common.cancel')}
            </Button>
            <Button type="submit" disabled={saving}>
              {saving ? t('common.saving') : t('common.save')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
