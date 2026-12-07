import { useMemo, type FormEvent } from 'react';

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
  FieldDescription,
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

type ConnectorFormDialogProps = {
  open: boolean;
  editing: boolean;
  detailLoading: boolean;
  form: FormState;
  saving: boolean;
  onFieldChange<K extends keyof FormState>(key: K, value: FormState[K]): void;
  onSubmit(event: FormEvent<HTMLFormElement>): void;
  onCancel(): void;
  onOpenChange(open: boolean): void;
};

export function ConnectorFormDialog({
  open,
  editing,
  detailLoading,
  form,
  saving,
  onFieldChange,
  onSubmit,
  onCancel,
  onOpenChange
}: ConnectorFormDialogProps) {
  const { t } = useI18n();
  const formStatusItems = useMemo(
    () => [
      { value: STATUS_ACTIVE, label: t('connectors.status.active') },
      { value: STATUS_DISABLED, label: t('connectors.status.disabled') }
    ],
    [t]
  );

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="flex max-h-[calc(100dvh-2rem)] flex-col gap-0 overflow-hidden p-0 sm:max-w-2xl">
        <DialogHeader className="border-b p-4 pr-12">
          <DialogTitle>
            {editing ? t('connectors.form.editTitle') : t('connectors.form.createTitle')}
          </DialogTitle>
          <DialogDescription>{t('connectors.form.description')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit} className="flex min-h-0 flex-1 flex-col">
          <div className="min-h-0 flex-1 space-y-6 overflow-y-auto overscroll-contain p-4">
            <FieldGroup className="grid gap-4 sm:grid-cols-2">
              <Field>
                <FieldLabel htmlFor="connector-name">{t('connectors.form.name')}</FieldLabel>
                <Input
                  id="connector-name"
                  value={form.connName}
                  onChange={(event) => onFieldChange('connName', event.target.value)}
                  required
                />
              </Field>
              <Field>
                <FieldLabel>{t('connectors.form.status')}</FieldLabel>
                <Select
                  value={form.status}
                  onValueChange={(value) => {
                    if (value) {
                      onFieldChange('status', String(value));
                    }
                  }}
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
                <FieldLabel htmlFor="connector-provider-url">
                  {t('connectors.form.providerUrl')}
                </FieldLabel>
                <Input
                  id="connector-provider-url"
                  value={form.providerUrl}
                  placeholder="https://hr.example.com/api"
                  onChange={(event) => onFieldChange('providerUrl', event.target.value)}
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="connector-principal">
                  {t('connectors.form.principal')}
                </FieldLabel>
                <Input
                  id="connector-principal"
                  value={form.principal}
                  autoComplete="off"
                  onChange={(event) => onFieldChange('principal', event.target.value)}
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="connector-credentials">
                  {t('connectors.form.credentials')}
                </FieldLabel>
                <Input
                  id="connector-credentials"
                  type="password"
                  value={form.credentials}
                  autoComplete="new-password"
                  disabled={detailLoading}
                  onChange={(event) => onFieldChange('credentials', event.target.value)}
                />
                <FieldDescription>{t('connectors.form.credentialsHint')}</FieldDescription>
              </Field>
              <Field className="sm:col-span-2">
                <FieldLabel htmlFor="connector-scheduler">
                  {t('connectors.form.scheduler')}
                </FieldLabel>
                <Input
                  id="connector-scheduler"
                  value={form.scheduler}
                  placeholder="0 0 1 * * ?"
                  className="font-mono"
                  onChange={(event) => onFieldChange('scheduler', event.target.value)}
                />
                <FieldDescription>{t('connectors.form.schedulerHint')}</FieldDescription>
              </Field>
              <Field className="sm:col-span-2">
                <FieldLabel htmlFor="connector-filters">{t('connectors.form.filters')}</FieldLabel>
                <Textarea
                  id="connector-filters"
                  value={form.filters}
                  placeholder="status=ACTIVE"
                  className="font-mono"
                  onChange={(event) => onFieldChange('filters', event.target.value)}
                />
                <FieldDescription>{t('connectors.form.filtersHint')}</FieldDescription>
              </Field>
              <Field className="sm:col-span-2">
                <div className="flex items-center gap-2">
                  <Checkbox
                    id="connector-just-in-time"
                    checked={form.justInTime}
                    onCheckedChange={(value) => onFieldChange('justInTime', value === true)}
                  />
                  <label htmlFor="connector-just-in-time" className="cursor-pointer text-sm">
                    {t('connectors.form.justInTime')}
                  </label>
                </div>
                <FieldDescription>{t('connectors.form.justInTimeHint')}</FieldDescription>
              </Field>
              <Field className="sm:col-span-2">
                <FieldLabel htmlFor="connector-description">{t('connectors.form.note')}</FieldLabel>
                <Textarea
                  id="connector-description"
                  value={form.description}
                  onChange={(event) => onFieldChange('description', event.target.value)}
                />
              </Field>
            </FieldGroup>
          </div>
          <DialogFooter className="mx-0 mb-0 rounded-none">
            <Button type="button" variant="outline" disabled={saving} onClick={onCancel}>
              {t('connectors.form.cancel')}
            </Button>
            <Button type="submit" disabled={saving || detailLoading}>
              {saving ? t('connectors.form.saving') : t('connectors.form.submit')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
