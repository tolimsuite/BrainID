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
  FieldGroup,
  FieldLabel,
  Input,
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue
} from '@brainid/share-ui';

import type { SiemTargetView } from '../../../../services/siem';
import { useI18n } from '../../../../i18n';
import { FACILITY_LIMIT, STATUS_ACTIVE, STATUS_DISABLED, type FormState } from '../model';

type SiemTargetDialogProps = {
  open: boolean;
  editing: SiemTargetView | null;
  form: FormState;
  saving: boolean;
  onOpenChange(open: boolean): void;
  onFieldChange<K extends keyof FormState>(key: K, value: FormState[K]): void;
  onSubmit(event: FormEvent<HTMLFormElement>): void;
};

export function SiemTargetDialog({
  open,
  editing,
  form,
  saving,
  onOpenChange,
  onFieldChange,
  onSubmit
}: SiemTargetDialogProps) {
  const { t } = useI18n();

  const statusItems = useMemo(
    () => [
      { value: String(STATUS_ACTIVE), label: t('siem.status.active') },
      { value: String(STATUS_DISABLED), label: t('siem.status.disabled') }
    ],
    [t]
  );

  const protocolItems = useMemo(
    () => [
      { value: 'UDP', label: 'UDP' },
      { value: 'TCP', label: 'TCP' }
    ],
    []
  );

  const formatItems = useMemo(
    () => [
      { value: 'RFC5424', label: 'RFC 5424' },
      { value: 'CEF', label: 'CEF' }
    ],
    []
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
      <DialogContent className="sm:max-w-xl">
        <DialogHeader>
          <DialogTitle>
            {editing ? t('siem.form.editTitle') : t('siem.form.createTitle')}
          </DialogTitle>
          <DialogDescription>{t('siem.form.description')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit}>
          <FieldGroup className="grid gap-4 sm:grid-cols-2">
            <Field className="sm:col-span-2">
              <FieldLabel htmlFor="siem-name">{t('siem.form.name')}</FieldLabel>
              <Input
                id="siem-name"
                value={form.name}
                maxLength={128}
                onChange={(event) => onFieldChange('name', event.target.value)}
                required
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="siem-host">{t('siem.form.host')}</FieldLabel>
              <Input
                id="siem-host"
                value={form.host}
                maxLength={255}
                placeholder={t('siem.form.hostPlaceholder')}
                onChange={(event) => onFieldChange('host', event.target.value)}
                required
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="siem-port">{t('siem.form.port')}</FieldLabel>
              <Input
                id="siem-port"
                type="number"
                inputMode="numeric"
                min={1}
                max={65535}
                value={form.port}
                onChange={(event) => onFieldChange('port', event.target.value)}
                required
              />
            </Field>
            <Field>
              <FieldLabel>{t('siem.form.protocol')}</FieldLabel>
              <Select
                value={form.protocol}
                onValueChange={(value) => {
                  const protocol = String(value);
                  onFieldChange('protocol', protocol);
                  if (protocol !== 'TCP') {
                    onFieldChange('tls', false);
                  }
                }}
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
              <FieldLabel>{t('siem.form.format')}</FieldLabel>
              <Select
                value={form.format}
                onValueChange={(value) => onFieldChange('format', String(value))}
                items={formatItems}
              >
                <SelectTrigger className="w-full">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {formatItems.map((item) => (
                    <SelectItem key={item.value} value={item.value}>
                      {item.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </Field>
            <Field>
              <FieldLabel htmlFor="siem-facility">{t('siem.form.facility')}</FieldLabel>
              <Input
                id="siem-facility"
                type="number"
                inputMode="numeric"
                min={0}
                max={FACILITY_LIMIT}
                value={form.facility}
                onChange={(event) => onFieldChange('facility', event.target.value)}
                required
              />
              <p className="text-xs text-muted-foreground">{t('siem.form.facilityHint')}</p>
            </Field>
            <Field>
              <FieldLabel>{t('siem.form.status')}</FieldLabel>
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
            <Field orientation="horizontal" className="items-center sm:col-span-2">
              <Checkbox
                id="siem-tls"
                checked={form.tls}
                disabled={form.protocol !== 'TCP'}
                onCheckedChange={(value) => onFieldChange('tls', value === true)}
              />
              <FieldLabel htmlFor="siem-tls">{t('siem.form.tls')}</FieldLabel>
              <p className="text-xs text-muted-foreground">{t('siem.form.tlsHint')}</p>
            </Field>
          </FieldGroup>
          <DialogFooter className="mt-6">
            <Button
              type="button"
              variant="outline"
              disabled={saving}
              onClick={() => onOpenChange(false)}
            >
              {t('siem.form.cancel')}
            </Button>
            <Button type="submit" disabled={saving}>
              {saving ? t('siem.form.saving') : t('siem.form.submit')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
