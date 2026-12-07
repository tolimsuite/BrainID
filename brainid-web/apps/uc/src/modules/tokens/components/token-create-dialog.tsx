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
  FieldDescription,
  FieldGroup,
  FieldLabel,
  Input
} from '@brainid/share-ui';

import { FormAlert } from '../../../components/form-alert';
import { brandInputClass } from '../../../components/form-styles';
import { useI18n } from '../../../i18n';
import type { IssuedUcToken } from '../../../utils/uc-api';
import { useTokenForm } from '../hooks/use-token-form';

type TokenCreateDialogProps = {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  onCreated: (token: IssuedUcToken) => void;
};

export function TokenCreateDialog({ open, onOpenChange, onCreated }: TokenCreateDialogProps) {
  const { t } = useI18n();
  const { form, formError, busy, change, reset, submit } = useTokenForm();

  function close() {
    reset();
    onOpenChange(false);
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    const token = await submit(event);
    if (!token) {
      return;
    }
    close();
    onCreated(token);
  }

  return (
    <Dialog open={open} onOpenChange={(next) => (next ? onOpenChange(true) : close())}>
      <DialogContent className="max-w-md">
        <DialogHeader>
          <DialogTitle>{t('tokens.create')}</DialogTitle>
          <DialogDescription>{t('tokens.createDescription')}</DialogDescription>
        </DialogHeader>
        <form onSubmit={handleSubmit} className="space-y-4" aria-busy={busy}>
          <FieldGroup className="gap-4">
            <Field>
              <FieldLabel htmlFor="token-name">{t('tokens.name')}</FieldLabel>
              <Input
                id="token-name"
                className={brandInputClass}
                value={form.name}
                maxLength={200}
                placeholder={t('tokens.namePlaceholder')}
                onChange={(event) => change('name', event.target.value)}
                autoFocus
                required
              />
            </Field>
            <Field>
              <FieldLabel htmlFor="token-scopes">{t('tokens.scopes')}</FieldLabel>
              <Input
                id="token-scopes"
                className={brandInputClass}
                value={form.scopes}
                placeholder="openid profile"
                onChange={(event) => change('scopes', event.target.value)}
              />
              <FieldDescription>{t('tokens.scopesHint')}</FieldDescription>
            </Field>
            <Field>
              <FieldLabel htmlFor="token-expiry">{t('tokens.expiresInDays')}</FieldLabel>
              <Input
                id="token-expiry"
                className={brandInputClass}
                type="number"
                min={1}
                inputMode="numeric"
                value={form.expiresInDays}
                placeholder="90"
                onChange={(event) => change('expiresInDays', event.target.value)}
              />
              <FieldDescription>{t('tokens.expiresHint')}</FieldDescription>
            </Field>
          </FieldGroup>
          {formError ? <FormAlert message={formError} /> : null}
          <DialogFooter>
            <Button type="button" variant="outline" onClick={close}>
              {t('common.cancel')}
            </Button>
            <Button type="submit" variant="brand" disabled={busy}>
              {t('tokens.create')}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
