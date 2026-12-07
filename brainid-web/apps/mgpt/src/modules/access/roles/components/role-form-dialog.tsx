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
  SelectValue,
  Textarea
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { STATUS_ACTIVE, STATUS_DISABLED, type FormState } from '../model';

type RoleFormDialogProps = {
  open: boolean;
  editing: boolean;
  form: FormState;
  saving: boolean;
  onFieldChange<K extends keyof FormState>(key: K, value: FormState[K]): void;
  onSubmit(event: FormEvent<HTMLFormElement>): void;
  onCancel(): void;
  onOpenChange(open: boolean): void;
};

export function RoleFormDialog({
  open,
  editing,
  form,
  saving,
  onFieldChange,
  onSubmit,
  onCancel,
  onOpenChange
}: RoleFormDialogProps) {
  const { t } = useI18n();
  const formStatusItems = useMemo(
    () => [
      { value: String(STATUS_ACTIVE), label: t('roles.status.active') },
      { value: String(STATUS_DISABLED), label: t('roles.status.disabled') }
    ],
    [t]
  );

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-xl">
        <DialogHeader>
          <DialogTitle>
            {editing ? t('roles.form.editTitle') : t('roles.form.createTitle')}
          </DialogTitle>
          <DialogDescription>{t('roles.form.description')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit}>
          <FieldGroup className="grid gap-4 sm:grid-cols-2">
            <Field>
              <FieldLabel htmlFor="role-code">{t('roles.form.code')}</FieldLabel>
              <Input
                id="role-code"
                value={form.roleCode}
                onChange={(event) => onFieldChange('roleCode', event.target.value)}
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="role-name">{t('roles.form.name')}</FieldLabel>
              <Input
                id="role-name"
                value={form.roleName}
                onChange={(event) => onFieldChange('roleName', event.target.value)}
                required
              />
            </Field>
            <Field>
              <FieldLabel>{t('roles.form.status')}</FieldLabel>
              <Select
                value={form.status}
                onValueChange={(value) => onFieldChange('status', String(value))}
                items={formStatusItems}
              >
                <SelectTrigger className="w-full">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {formStatusItems.map((item) => (
                    <SelectItem key={item.value} value={item.value}>
                      {item.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </Field>
            <Field className="sm:col-span-2">
              <FieldLabel htmlFor="role-description">{t('roles.form.note')}</FieldLabel>
              <Textarea
                id="role-description"
                value={form.description}
                onChange={(event) => onFieldChange('description', event.target.value)}
              />
            </Field>
          </FieldGroup>
          <DialogFooter className="mt-6">
            <Button type="button" variant="outline" disabled={saving} onClick={onCancel}>
              {t('roles.form.cancel')}
            </Button>
            <Button type="submit" disabled={saving}>
              {saving ? t('roles.form.saving') : t('roles.form.submit')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
