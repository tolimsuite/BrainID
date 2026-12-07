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
import { RESOURCE_TYPES, STATUS_ACTIVE, STATUS_DISABLED, type FormState } from '../model';

type PermissionFormDialogProps = {
  open: boolean;
  editing: boolean;
  form: FormState;
  saving: boolean;
  onFieldChange<K extends keyof FormState>(key: K, value: FormState[K]): void;
  onSubmit(event: FormEvent<HTMLFormElement>): void;
  onCancel(): void;
  onOpenChange(open: boolean): void;
};

export function PermissionFormDialog({
  open,
  editing,
  form,
  saving,
  onFieldChange,
  onSubmit,
  onCancel,
  onOpenChange
}: PermissionFormDialogProps) {
  const { t } = useI18n();
  const formTypeItems = useMemo(
    () => RESOURCE_TYPES.map((item) => ({ value: item.value, label: t(item.labelKey) })),
    [t]
  );
  const formStatusItems = useMemo(
    () => [
      { value: STATUS_ACTIVE, label: t('permissions.status.active') },
      { value: STATUS_DISABLED, label: t('permissions.status.disabled') }
    ],
    [t]
  );

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle>
            {editing ? t('permissions.form.editTitle') : t('permissions.form.createTitle')}
          </DialogTitle>
          <DialogDescription>{t('permissions.form.description')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit}>
          <FieldGroup className="grid gap-4 sm:grid-cols-2">
            <Field>
              <FieldLabel htmlFor="permission-name">{t('permissions.form.name')}</FieldLabel>
              <Input
                id="permission-name"
                value={form.resourceName}
                onChange={(event) => onFieldChange('resourceName', event.target.value)}
                required
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="permission-code">{t('permissions.form.permission')}</FieldLabel>
              <Input
                id="permission-code"
                value={form.permission}
                placeholder="api:order:read"
                onChange={(event) => onFieldChange('permission', event.target.value)}
                required
              />
            </Field>
            <Field>
              <FieldLabel>{t('permissions.form.type')}</FieldLabel>
              <Select
                value={form.resourceType}
                onValueChange={(value) => onFieldChange('resourceType', String(value))}
                items={formTypeItems}
              >
                <SelectTrigger className="w-full">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {formTypeItems.map((item) => (
                    <SelectItem key={item.value} value={item.value}>
                      {item.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </Field>
            <Field>
              <FieldLabel>{t('permissions.form.status')}</FieldLabel>
              <Select
                value={form.status}
                onValueChange={(value) => onFieldChange('status', String(value))}
                items={formStatusItems}
              >
                <SelectTrigger className="w-full">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value={STATUS_ACTIVE}>{t('permissions.status.active')}</SelectItem>
                  <SelectItem value={STATUS_DISABLED}>
                    {t('permissions.status.disabled')}
                  </SelectItem>
                </SelectContent>
              </Select>
            </Field>
            <Field>
              <FieldLabel htmlFor="permission-url">{t('permissions.form.url')}</FieldLabel>
              <Input
                id="permission-url"
                value={form.resourceUrl}
                placeholder="/api/orders"
                onChange={(event) => onFieldChange('resourceUrl', event.target.value)}
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="permission-action">{t('permissions.form.action')}</FieldLabel>
              <Input
                id="permission-action"
                value={form.resourceAction}
                placeholder="GET"
                onChange={(event) => onFieldChange('resourceAction', event.target.value)}
              />
            </Field>
            <Field className="sm:col-span-2">
              <FieldLabel htmlFor="permission-description">{t('permissions.form.note')}</FieldLabel>
              <Textarea
                id="permission-description"
                value={form.description}
                onChange={(event) => onFieldChange('description', event.target.value)}
              />
            </Field>
          </FieldGroup>
          <DialogFooter className="mt-6">
            <Button type="button" variant="outline" disabled={saving} onClick={onCancel}>
              {t('permissions.form.cancel')}
            </Button>
            <Button type="submit" disabled={saving}>
              {saving ? t('permissions.form.saving') : t('permissions.form.submit')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
