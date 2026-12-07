import type { FormEvent } from 'react';

import {
  Button,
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
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { KEY_ALGORITHMS, KEY_PURPOSES, type RotateKeyForm } from '../model';

interface RotateKeyDialogProps {
  open: boolean;
  form: RotateKeyForm;
  rotating: boolean;
  onOpenChange: (open: boolean) => void;
  onFormChange: (patch: Partial<RotateKeyForm>) => void;
  onSubmit: (event: FormEvent<HTMLFormElement>) => void;
  onClose: () => void;
}

export function RotateKeyDialog({
  open,
  form,
  rotating,
  onOpenChange,
  onFormChange,
  onSubmit,
  onClose
}: RotateKeyDialogProps) {
  const { t } = useI18n();

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{t('signingKeys.rotateTitle')}</DialogTitle>
          <DialogDescription>{t('signingKeys.rotateDescription')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit}>
          <FieldGroup className="grid gap-4">
            <Field>
              <FieldLabel>{t('signingKeys.form.purpose')}</FieldLabel>
              <Select
                value={form.purpose}
                onValueChange={(value) => onFormChange({ purpose: String(value ?? '') })}
                items={KEY_PURPOSES.map((purpose) => ({ value: purpose, label: purpose }))}
              >
                <SelectTrigger className="w-full">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {KEY_PURPOSES.map((purpose) => (
                    <SelectItem key={purpose} value={purpose}>
                      {purpose}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </Field>
            <Field>
              <FieldLabel>{t('signingKeys.form.algorithm')}</FieldLabel>
              <Select
                value={form.algorithm}
                onValueChange={(value) => onFormChange({ algorithm: String(value ?? '') })}
                items={KEY_ALGORITHMS.map((algorithm) => ({
                  value: algorithm,
                  label: algorithm
                }))}
              >
                <SelectTrigger className="w-full">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {KEY_ALGORITHMS.map((algorithm) => (
                    <SelectItem key={algorithm} value={algorithm}>
                      {algorithm}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </Field>
            <Field>
              <FieldLabel htmlFor="rotate-name">{t('common.name')}</FieldLabel>
              <Input
                id="rotate-name"
                value={form.name}
                onChange={(event) => onFormChange({ name: event.target.value })}
              />
            </Field>
          </FieldGroup>
          <DialogFooter className="mt-6">
            <Button type="button" variant="outline" disabled={rotating} onClick={onClose}>
              {t('common.cancel')}
            </Button>
            <Button type="submit" disabled={rotating}>
              {rotating ? t('common.saving') : t('common.save')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
