import { useState } from 'react';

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
  Textarea
} from '@brainid/share-ui';

import { useI18n } from '../../../../i18n';
import {
  fetchPolicyActions,
  fetchPolicyObjects,
  fetchPolicyRoles
} from '../../../../services/authorization-admin';
import { describeError } from '../../../../utils/errors';

export function PolicyInspectorDialog({
  open,
  onOpenChange
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
}) {
  const { t } = useI18n();
  const [form, setForm] = useState({ subject: '', domain: '', object: '' });
  const [result, setResult] = useState('');
  const [busy, setBusy] = useState(false);

  async function inspect(kind: 'roles' | 'objects' | 'actions') {
    if (busy) {
      return;
    }
    setBusy(true);
    try {
      const value =
        kind === 'roles'
          ? await fetchPolicyRoles(form.subject.trim())
          : kind === 'objects'
            ? await fetchPolicyObjects(form.subject.trim(), form.domain.trim() || undefined)
            : await fetchPolicyActions(
                form.subject.trim(),
                form.object.trim(),
                form.domain.trim() || undefined
              );
      setResult(JSON.stringify(value, null, 2) ?? '');
    } catch (error) {
      setResult(describeError(error, t('common.loadFailed')));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Dialog open={open} onOpenChange={(next) => !busy && onOpenChange(next)}>
      <DialogContent className="sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle>{t('authorization.policies.inspectTitle')}</DialogTitle>
          <DialogDescription>{t('authorization.policies.inspectDescription')}</DialogDescription>
        </DialogHeader>
        <FieldGroup className="grid gap-4 sm:grid-cols-3">
          <Field>
            <FieldLabel htmlFor="inspect-subject">
              {t('authorization.policies.form.subject')}
            </FieldLabel>
            <Input
              id="inspect-subject"
              value={form.subject}
              onChange={(event) =>
                setForm((current) => ({ ...current, subject: event.target.value }))
              }
            />
          </Field>
          <Field>
            <FieldLabel htmlFor="inspect-domain">
              {t('authorization.policies.form.domain')}
            </FieldLabel>
            <Input
              id="inspect-domain"
              value={form.domain}
              onChange={(event) =>
                setForm((current) => ({ ...current, domain: event.target.value }))
              }
            />
          </Field>
          <Field>
            <FieldLabel htmlFor="inspect-object">
              {t('authorization.policies.form.object')}
            </FieldLabel>
            <Input
              id="inspect-object"
              value={form.object}
              onChange={(event) =>
                setForm((current) => ({ ...current, object: event.target.value }))
              }
            />
          </Field>
        </FieldGroup>
        <div className="mt-4 flex flex-wrap gap-2">
          <Button type="button" size="sm" disabled={busy} onClick={() => void inspect('roles')}>
            {t('authorization.policies.subjectRoles')}
          </Button>
          <Button
            type="button"
            size="sm"
            variant="outline"
            disabled={busy}
            onClick={() => void inspect('objects')}
          >
            {t('authorization.policies.subjectObjects')}
          </Button>
          <Button
            type="button"
            size="sm"
            variant="outline"
            disabled={busy}
            onClick={() => void inspect('actions')}
          >
            {t('authorization.policies.subjectActions')}
          </Button>
        </div>
        <Textarea readOnly rows={12} className="mt-4 font-mono text-xs" value={result} />
        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            {t('common.close')}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
