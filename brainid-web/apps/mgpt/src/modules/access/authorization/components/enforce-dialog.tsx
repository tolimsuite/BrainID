import { useState, type FormEvent } from 'react';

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
  toast
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import { enforcePolicy } from '../../../../services/authorization-admin';
import { describeError } from '../../../../utils/errors';

export function EnforceDialog({
  open,
  onOpenChange
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
}) {
  const { t } = useI18n();
  const [form, setForm] = useState({ sub: '', dom: '', obj: '', act: '' });
  const [checking, setChecking] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (checking) {
      return;
    }
    setChecking(true);
    try {
      const result = await enforcePolicy(form);
      if (result.allowed) {
        toast.success(t('authorization.policies.allowed'), { id: 'policy-enforce' });
      } else {
        toast.warning(t('authorization.policies.denied'), { id: 'policy-enforce' });
      }
    } catch (error) {
      toast.error(describeError(error, t('common.saveFailed')), { id: 'policy-enforce' });
    } finally {
      setChecking(false);
    }
  }

  return (
    <Dialog open={open} onOpenChange={(next) => !checking && onOpenChange(next)}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{t('authorization.policies.enforceTitle')}</DialogTitle>
          <DialogDescription>{t('authorization.policies.enforceDescription')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={submit}>
          <FieldGroup className="grid gap-4">
            {(
              [
                ['sub', 'authorization.policies.form.subject'],
                ['dom', 'authorization.policies.form.domain'],
                ['obj', 'authorization.policies.form.object'],
                ['act', 'authorization.policies.form.action']
              ] as const
            ).map(([key, labelKey]) => (
              <Field key={key}>
                <FieldLabel htmlFor={`enforce-${key}`}>{t(labelKey)}</FieldLabel>
                <Input
                  id={`enforce-${key}`}
                  value={form[key]}
                  onChange={(event) =>
                    setForm((current) => ({ ...current, [key]: event.target.value }))
                  }
                  required
                />
              </Field>
            ))}
          </FieldGroup>
          <DialogFooter className="mt-6">
            <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
              {t('common.close')}
            </Button>
            <Button type="submit" disabled={checking}>
              {checking ? t('common.loading') : t('authorization.policies.enforce')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
