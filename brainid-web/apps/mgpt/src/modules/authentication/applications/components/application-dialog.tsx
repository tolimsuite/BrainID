import { useMemo, type FormEvent } from 'react';

import type { ApplicationDto } from '@brainid/api-client';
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
import { PROTOCOLS, STATUS_ACTIVE, STATUS_DISABLED, type FormState } from '../model';

type ApplicationDialogProps = {
  open: boolean;
  editing: ApplicationDto | null;
  form: FormState;
  saving: boolean;
  onOpenChange(open: boolean): void;
  onFieldChange<K extends keyof FormState>(key: K, value: FormState[K]): void;
  onSubmit(event: FormEvent<HTMLFormElement>): void;
};

export function ApplicationDialog({
  open,
  editing,
  form,
  saving,
  onOpenChange,
  onFieldChange,
  onSubmit
}: ApplicationDialogProps) {
  const { t } = useI18n();

  const formStatusItems = useMemo(
    () => [
      { value: String(STATUS_ACTIVE), label: t('applications.status.active') },
      { value: String(STATUS_DISABLED), label: t('applications.status.disabled') }
    ],
    [t]
  );

  const protocolItems = useMemo(
    () => PROTOCOLS.map((item) => ({ value: item.value, label: t(item.labelKey) })),
    [t]
  );

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        if (!saving) {
          onOpenChange(next);
        }
      }}
    >
      <DialogContent className="sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle>
            {editing ? t('applications.form.editTitle') : t('applications.form.createTitle')}
          </DialogTitle>
          <DialogDescription>{t('applications.form.description')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit}>
          <FieldGroup className="grid gap-4 sm:grid-cols-2">
            <Field>
              <FieldLabel htmlFor="application-name">{t('applications.form.name')}</FieldLabel>
              <Input
                id="application-name"
                value={form.appName}
                onChange={(event) => onFieldChange('appName', event.target.value)}
                required
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="application-category">
                {t('applications.form.category')}
              </FieldLabel>
              <Input
                id="application-category"
                value={form.category}
                onChange={(event) => onFieldChange('category', event.target.value)}
              />
            </Field>
            <Field>
              <FieldLabel>{t('applications.form.protocol')}</FieldLabel>
              <Select
                value={form.protocol}
                onValueChange={(value) => onFieldChange('protocol', String(value))}
                items={protocolItems}
              >
                <SelectTrigger className="w-full">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {protocolItems.map((item) => (
                    <SelectItem key={item.value} value={item.value}>
                      {item.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </Field>
            <Field>
              <FieldLabel htmlFor="application-login-url">
                {t('applications.form.loginUrl')}
              </FieldLabel>
              <Input
                id="application-login-url"
                value={form.loginUrl}
                placeholder="https://app.example.com"
                onChange={(event) => onFieldChange('loginUrl', event.target.value)}
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="application-vendor">{t('applications.form.vendor')}</FieldLabel>
              <Input
                id="application-vendor"
                value={form.vendor}
                onChange={(event) => onFieldChange('vendor', event.target.value)}
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="application-vendor-url">
                {t('applications.form.vendorUrl')}
              </FieldLabel>
              <Input
                id="application-vendor-url"
                value={form.vendorUrl}
                onChange={(event) => onFieldChange('vendorUrl', event.target.value)}
              />
            </Field>
            <Field>
              <FieldLabel>{t('applications.form.status')}</FieldLabel>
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
              <FieldLabel htmlFor="application-description">
                {t('applications.form.note')}
              </FieldLabel>
              <Textarea
                id="application-description"
                value={form.description}
                onChange={(event) => onFieldChange('description', event.target.value)}
              />
            </Field>
          </FieldGroup>
          <DialogFooter className="mt-6">
            <Button
              type="button"
              variant="outline"
              disabled={saving}
              onClick={() => onOpenChange(false)}
            >
              {t('applications.form.cancel')}
            </Button>
            <Button type="submit" disabled={saving}>
              {saving ? t('applications.form.saving') : t('applications.form.submit')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
