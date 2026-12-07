import { useMemo, type FormEvent } from 'react';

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
import type { UserTagView } from '../../../../services/user-tags';
import { COLOR_PATTERN, STATUS_ACTIVE, STATUS_DISABLED } from '../model';
import type { TagForm, TagFormChange } from '../model';

interface UserTagDialogProps {
  open: boolean;
  editing: UserTagView | null;
  form: TagForm;
  saving: boolean;
  onOpenChange: (open: boolean) => void;
  onFieldChange: TagFormChange;
  onClose: () => void;
  onSubmit: (event: FormEvent<HTMLFormElement>) => void;
}

export function UserTagDialog({
  open,
  editing,
  form,
  saving,
  onOpenChange,
  onFieldChange,
  onClose,
  onSubmit
}: UserTagDialogProps) {
  const { t } = useI18n();

  const statusItems = useMemo(
    () => [
      { value: String(STATUS_ACTIVE), label: t('tags.status.active') },
      { value: String(STATUS_DISABLED), label: t('tags.status.disabled') }
    ],
    [t]
  );

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-lg">
        <DialogHeader>
          <DialogTitle>
            {editing ? t('tags.form.editTitle') : t('tags.form.createTitle')}
          </DialogTitle>
          <DialogDescription>{t('tags.form.description')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit}>
          <FieldGroup className="grid gap-4">
            <Field>
              <FieldLabel htmlFor="tag-name">{t('tags.form.name')}</FieldLabel>
              <Input
                id="tag-name"
                value={form.name}
                maxLength={100}
                onChange={(event) => onFieldChange('name', event.target.value)}
                required
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="tag-color">{t('tags.form.color')}</FieldLabel>
              <div className="flex items-center gap-2">
                <span
                  aria-hidden="true"
                  className="size-6 shrink-0 rounded-md border border-border bg-muted-foreground/20"
                  style={
                    COLOR_PATTERN.test(form.color.trim())
                      ? { backgroundColor: form.color.trim() }
                      : undefined
                  }
                />
                <Input
                  id="tag-color"
                  value={form.color}
                  maxLength={32}
                  placeholder={t('tags.form.colorPlaceholder')}
                  onChange={(event) => onFieldChange('color', event.target.value)}
                />
              </div>
              <p className="text-xs text-muted-foreground">{t('tags.form.colorHint')}</p>
            </Field>
            <Field>
              <FieldLabel>{t('tags.form.status')}</FieldLabel>
              <Select
                value={form.status}
                onValueChange={(value) => onFieldChange('status', String(value))}
                items={statusItems}
              >
                <SelectTrigger className="w-full">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {statusItems.map((item) => (
                    <SelectItem key={item.value} value={item.value}>
                      {item.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </Field>
          </FieldGroup>
          <DialogFooter className="mt-6">
            <Button type="button" variant="outline" disabled={saving} onClick={onClose}>
              {t('tags.form.cancel')}
            </Button>
            <Button type="submit" disabled={saving}>
              {saving ? t('tags.form.saving') : t('tags.form.submit')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
