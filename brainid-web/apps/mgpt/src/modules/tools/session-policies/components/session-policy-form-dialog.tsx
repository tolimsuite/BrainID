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
import type { SessionPolicyView } from '../../../../services/session-policies';
import {
  ABSOLUTE_TIMEOUT_LIMIT,
  IDLE_TIMEOUT_LIMIT,
  MAX_CONCURRENT_LIMIT,
  type SessionPolicyFormState
} from '../model';

interface SessionPolicyFormDialogProps {
  open: boolean;
  editing: SessionPolicyView | null;
  form: SessionPolicyFormState;
  statusItems: { value: string; label: string }[];
  saving: boolean;
  onFieldChange: <K extends keyof SessionPolicyFormState>(
    key: K,
    value: SessionPolicyFormState[K]
  ) => void;
  onSubmit: (event: FormEvent<HTMLFormElement>) => void;
  onOpenChange: (open: boolean) => void;
  onClose: () => void;
}

export function SessionPolicyFormDialog({
  open,
  editing,
  form,
  statusItems,
  saving,
  onFieldChange,
  onSubmit,
  onOpenChange,
  onClose
}: SessionPolicyFormDialogProps) {
  const { t } = useI18n();

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-lg">
        <DialogHeader>
          <DialogTitle>
            {editing ? t('sessionPolicies.form.editTitle') : t('sessionPolicies.form.createTitle')}
          </DialogTitle>
          <DialogDescription>{t('sessionPolicies.form.description')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={onSubmit}>
          <FieldGroup className="grid gap-4">
            <Field>
              <FieldLabel htmlFor="session-policy-max-concurrent">
                {t('sessionPolicies.form.maxConcurrent')}
              </FieldLabel>
              <Input
                id="session-policy-max-concurrent"
                type="number"
                inputMode="numeric"
                min={1}
                max={MAX_CONCURRENT_LIMIT}
                value={form.maxConcurrent}
                onChange={(event) => onFieldChange('maxConcurrent', event.target.value)}
                required
              />
              <p className="text-xs text-muted-foreground">
                {t('sessionPolicies.form.maxConcurrentHint')}
              </p>
            </Field>
            <Field>
              <FieldLabel htmlFor="session-policy-idle">
                {t('sessionPolicies.form.idleTimeout')}
              </FieldLabel>
              <Input
                id="session-policy-idle"
                type="number"
                inputMode="numeric"
                min={60}
                max={IDLE_TIMEOUT_LIMIT}
                value={form.idleTimeoutSeconds}
                onChange={(event) => onFieldChange('idleTimeoutSeconds', event.target.value)}
                required
              />
              <p className="text-xs text-muted-foreground">
                {t('sessionPolicies.form.idleTimeoutHint')}
              </p>
            </Field>
            <Field>
              <FieldLabel htmlFor="session-policy-absolute">
                {t('sessionPolicies.form.absoluteTimeout')}
              </FieldLabel>
              <Input
                id="session-policy-absolute"
                type="number"
                inputMode="numeric"
                min={60}
                max={ABSOLUTE_TIMEOUT_LIMIT}
                value={form.absoluteTimeoutSeconds}
                onChange={(event) => onFieldChange('absoluteTimeoutSeconds', event.target.value)}
                required
              />
              <p className="text-xs text-muted-foreground">
                {t('sessionPolicies.form.absoluteTimeoutHint')}
              </p>
            </Field>
            <Field>
              <FieldLabel>{t('sessionPolicies.form.status')}</FieldLabel>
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
              {t('sessionPolicies.form.cancel')}
            </Button>
            <Button type="submit" disabled={saving}>
              {saving ? t('sessionPolicies.form.saving') : t('sessionPolicies.form.submit')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
