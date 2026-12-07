import type { FormEvent } from 'react';

import { FileUpIcon } from 'lucide-react';

import {
  Button,
  Checkbox,
  Dialog,
  DialogContent,
  DialogDescription,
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
import type { CreateFormState, SourceType } from '../model';
import { MigrationSourceTabs } from './migration-source-tabs';

type MigrationCreateDialogProps = {
  open: boolean;
  sourceType: SourceType;
  form: CreateFormState;
  creating: boolean;
  onOpenChange(open: boolean): void;
  onSourceTypeChange(value: SourceType): void;
  onFieldChange: <K extends keyof CreateFormState>(key: K, value: CreateFormState[K]) => void;
  onSubmit(event: FormEvent<HTMLFormElement>): void;
  onCancel(): void;
};

export function MigrationCreateDialog({
  open,
  sourceType,
  form,
  creating,
  onOpenChange,
  onSourceTypeChange,
  onFieldChange,
  onSubmit,
  onCancel
}: MigrationCreateDialogProps) {
  const { t } = useI18n();

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle>{t('migrations.form.createTitle')}</DialogTitle>
          <DialogDescription>{t('migrations.form.description')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit}>
          <FieldGroup className="grid gap-4">
            <Field>
              <FieldLabel htmlFor="migration-name">{t('migrations.form.name')}</FieldLabel>
              <Input
                id="migration-name"
                value={form.name}
                maxLength={100}
                onChange={(event) => onFieldChange('name', event.target.value)}
                required
              />
            </Field>
            <MigrationSourceTabs
              sourceType={sourceType}
              form={form}
              onSourceTypeChange={onSourceTypeChange}
              onFieldChange={onFieldChange}
            />
            <Field>
              <FieldLabel htmlFor="migration-mapping">{t('migrations.form.mapping')}</FieldLabel>
              <Textarea
                id="migration-mapping"
                className="min-h-32 font-mono text-xs"
                value={form.mapping}
                onChange={(event) => onFieldChange('mapping', event.target.value)}
              />
              <p className="text-xs text-muted-foreground">{t('migrations.form.mappingHint')}</p>
            </Field>
            <Field orientation="horizontal" className="items-center">
              <Checkbox
                id="migration-dry-run"
                checked={form.dryRun}
                onCheckedChange={(value) => onFieldChange('dryRun', value === true)}
              />
              <FieldLabel htmlFor="migration-dry-run">{t('migrations.form.dryRun')}</FieldLabel>
              <p className="text-xs text-muted-foreground">{t('migrations.form.dryRunHint')}</p>
            </Field>
          </FieldGroup>
          <DialogFooter className="mt-6">
            <Button type="button" variant="outline" disabled={creating} onClick={onCancel}>
              {t('migrations.form.cancel')}
            </Button>
            <Button type="submit" disabled={creating}>
              {creating ? (
                t('migrations.form.saving')
              ) : (
                <>
                  <FileUpIcon className="size-4" />
                  {t('migrations.form.submit')}
                </>
              )}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
