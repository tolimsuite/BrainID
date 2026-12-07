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
  PasswordInput
} from '@brainid/share-ui';

import { FormAlert } from '../../../components/form-alert';
import { brandInputClass } from '../../../components/form-styles';
import { useI18n } from '../../../i18n';
import type { UcProfile } from '../../../utils/uc-api';
import { useContactChange } from '../hooks/use-contact-change';
import type { ContactKind } from '../model';

type ContactChangeDialogProps = {
  kind: ContactKind;
  open: boolean;
  onOpenChange: (open: boolean) => void;
  onChanged: (profile: UcProfile) => void;
};

export function ContactChangeDialog({
  kind,
  open,
  onOpenChange,
  onChanged
}: ContactChangeDialogProps) {
  const { t } = useI18n();
  const contact = useContactChange(kind);
  const valueId = `contact-${kind}-value`;
  const passwordId = `contact-${kind}-password`;
  const codeId = `contact-${kind}-code`;
  const title = kind === 'email' ? t('profile.changeEmail') : t('profile.changeMobile');
  const valueLabel = kind === 'email' ? t('profile.newEmail') : t('profile.newMobile');

  function close() {
    contact.reset();
    onOpenChange(false);
  }

  function requestClose() {
    if (contact.sending || contact.confirming) {
      return;
    }
    close();
  }

  async function handleRequest(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    await contact.requestCode();
  }

  async function handleConfirm(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const updated = await contact.confirmChange();
    if (!updated) {
      return;
    }
    close();
    onChanged(updated);
  }

  return (
    <Dialog open={open} onOpenChange={(next) => (next ? onOpenChange(true) : requestClose())}>
      <DialogContent className="max-w-md">
        <DialogHeader>
          <DialogTitle>{title}</DialogTitle>
          <DialogDescription>{t('profile.contactDescription')}</DialogDescription>
        </DialogHeader>
        {contact.step === 'request' ? (
          <form onSubmit={handleRequest} className="space-y-4" aria-busy={contact.sending}>
            <FieldGroup className="gap-4">
              <Field>
                <FieldLabel htmlFor={valueId}>{valueLabel}</FieldLabel>
                <Input
                  id={valueId}
                  type={kind === 'email' ? 'email' : 'tel'}
                  autoComplete={kind === 'email' ? 'email' : 'tel'}
                  className={brandInputClass}
                  value={contact.value}
                  onChange={(event) => {
                    contact.setValue(event.target.value);
                    contact.setFormError('');
                  }}
                  autoFocus
                  required
                />
              </Field>
              <Field>
                <FieldLabel htmlFor={passwordId}>{t('profile.currentPassword')}</FieldLabel>
                <PasswordInput
                  id={passwordId}
                  autoComplete="current-password"
                  className={brandInputClass}
                  showPasswordLabel={t('password.showPassword')}
                  hidePasswordLabel={t('password.hidePassword')}
                  value={contact.password}
                  onChange={(event) => {
                    contact.setPassword(event.target.value);
                    contact.setFormError('');
                  }}
                  required
                />
              </Field>
            </FieldGroup>
            {contact.formError ? <FormAlert message={contact.formError} /> : null}
            <p role="status" aria-live="polite" className="text-sm text-muted-foreground">
              {contact.sending ? t('common.loading') : null}
            </p>
            <DialogFooter>
              <Button
                type="button"
                variant="outline"
                disabled={contact.sending || contact.confirming}
                onClick={requestClose}
              >
                {t('common.cancel')}
              </Button>
              <Button type="submit" variant="brand" disabled={contact.sending}>
                {t('profile.sendCode')}
              </Button>
            </DialogFooter>
          </form>
        ) : (
          <form onSubmit={handleConfirm} className="space-y-4" aria-busy={contact.confirming}>
            <p role="status" aria-live="polite" className="text-sm text-muted-foreground">
              {contact.sending
                ? t('common.loading')
                : t('profile.codeSent', { destination: contact.destination })}
            </p>
            <FieldGroup className="gap-4">
              <Field>
                <FieldLabel htmlFor={codeId}>{t('profile.code')}</FieldLabel>
                <Input
                  id={codeId}
                  inputMode="numeric"
                  autoComplete="one-time-code"
                  maxLength={6}
                  className={brandInputClass}
                  value={contact.code}
                  onChange={(event) => {
                    contact.setCode(event.target.value.replace(/\D/g, ''));
                    contact.setFormError('');
                  }}
                  autoFocus
                  required
                />
              </Field>
            </FieldGroup>
            {contact.formError ? <FormAlert message={contact.formError} /> : null}
            <div className="flex items-center justify-between gap-2">
              <Button
                type="button"
                variant="ghost"
                size="sm"
                disabled={contact.sending || contact.countdown > 0}
                onClick={() => void contact.requestCode()}
              >
                {t('profile.sendCode')}
              </Button>
              <span role="status" aria-live="polite" className="text-xs text-muted-foreground">
                {contact.countdown > 0 ? `${contact.countdown}s` : null}
              </span>
            </div>
            <DialogFooter>
              <Button
                type="button"
                variant="outline"
                disabled={contact.sending || contact.confirming}
                onClick={requestClose}
              >
                {t('common.cancel')}
              </Button>
              <Button type="submit" variant="brand" disabled={contact.confirming}>
                {t('profile.confirmChange')}
              </Button>
            </DialogFooter>
          </form>
        )}
      </DialogContent>
    </Dialog>
  );
}
