import { useEffect, useState, type FormEvent } from 'react';

import {
  Button,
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
  SelectValue
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import type { OrganizationOption } from '../../list/user-form';

type InvitationCreateDialogProps = {
  open: boolean;
  creating: boolean;
  organizationOptions: OrganizationOption[];
  onOpenChange(open: boolean): void;
  onSubmit(values: { email: string; orgId: string; ttlHours?: number }): Promise<boolean>;
};

export function InvitationCreateDialog({
  open,
  creating,
  organizationOptions,
  onOpenChange,
  onSubmit
}: InvitationCreateDialogProps) {
  const { t } = useI18n();
  const [email, setEmail] = useState('');
  const [orgId, setOrgId] = useState('');
  const [ttlHours, setTtlHours] = useState('72');

  useEffect(() => {
    if (open) {
      setEmail('');
      setOrgId('');
      setTtlHours('72');
    }
  }, [open]);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const success = await onSubmit({
      email: email.trim(),
      orgId,
      ttlHours: Number(ttlHours) || undefined
    });
    if (success) {
      setEmail('');
      setOrgId('');
    }
  }

  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        if (!creating) {
          onOpenChange(next);
        }
      }}
    >
      <DialogContent className="sm:max-w-lg">
        <DialogHeader>
          <DialogTitle>{t('lifecycle.invitations.createTitle')}</DialogTitle>
          <DialogDescription>{t('lifecycle.invitations.createDescription')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={(event) => void handleSubmit(event)}>
          <FieldGroup className="grid gap-4">
            <Field>
              <FieldLabel htmlFor="invitation-email">
                {t('lifecycle.invitations.form.email')}
              </FieldLabel>
              <Input
                id="invitation-email"
                type="email"
                value={email}
                autoFocus
                required
                onChange={(event) => setEmail(event.target.value)}
              />
            </Field>
            <Field>
              <FieldLabel>{t('lifecycle.invitations.form.organization')}</FieldLabel>
              <Select
                value={orgId}
                onValueChange={(value) => {
                  if (value !== null) {
                    setOrgId(String(value));
                  }
                }}
                items={organizationOptions}
              >
                <SelectTrigger className="w-full">
                  <SelectValue
                    placeholder={t('lifecycle.invitations.form.organizationPlaceholder')}
                  />
                </SelectTrigger>
                <SelectContent>
                  {organizationOptions.map((option) => (
                    <SelectItem
                      key={option.value}
                      value={option.value}
                      style={{ paddingLeft: `${0.375 + option.depth * 1.25}rem` }}
                    >
                      {option.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
              <FieldDescription>
                {t('lifecycle.invitations.form.organizationHint')}
              </FieldDescription>
            </Field>
            <Field>
              <FieldLabel htmlFor="invitation-ttl">
                {t('lifecycle.invitations.form.ttlHours')}
              </FieldLabel>
              <Input
                id="invitation-ttl"
                type="number"
                min={1}
                max={720}
                value={ttlHours}
                onChange={(event) => setTtlHours(event.target.value)}
              />
            </Field>
          </FieldGroup>
          <DialogFooter className="mt-6">
            <Button
              type="button"
              variant="outline"
              disabled={creating}
              onClick={() => onOpenChange(false)}
            >
              {t('common.cancel')}
            </Button>
            <Button type="submit" disabled={creating || !email.trim() || !orgId}>
              {creating ? t('common.saving') : t('lifecycle.invitations.createAction')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
