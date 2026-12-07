import { useRef, useState, type FormEvent } from 'react';

import type { AcceptedAccount } from '@brainid/authentication';
import {
  Button,
  Field,
  FieldDescription,
  FieldError,
  FieldGroup,
  FieldLabel,
  Input,
  PasswordInput,
  toast
} from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { authClient } from '../../../utils/client';
import { localizeError } from '../../../utils/errors';
import { validateInvitationForm, type InvitationFormErrorKey } from '../../../utils/invitation';

type InvitationFormProps = {
  token: string;
  onAccepted: (account: AcceptedAccount) => void;
};

export function InvitationForm({ token, onAccepted }: InvitationFormProps) {
  const { t } = useI18n();
  const [displayName, setDisplayName] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [fieldError, setFieldError] = useState<InvitationFormErrorKey | null>(null);
  const [formError, setFormError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const passwordRef = useRef<HTMLInputElement>(null);
  const confirmPasswordRef = useRef<HTMLInputElement>(null);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    const invalid = validateInvitationForm(password, confirmPassword);
    if (invalid) {
      setFieldError(invalid);
      (invalid === 'passwordMismatch' ? confirmPasswordRef : passwordRef).current?.focus();
      toast.error(t(`invitation.${invalid}`), { id: 'invitation-input' });
      return;
    }
    setFieldError(null);
    setFormError('');
    setSubmitting(true);

    try {
      const account = await authClient.acceptInvitation({
        token,
        password,
        displayName: displayName.trim() || undefined
      });
      toast.success(t('invitation.successTitle'), { id: 'invitation-accept' });
      onAccepted(account);
    } catch (acceptError) {
      const message = localizeError(acceptError, t('invitation.failed'), t);
      setFormError(message);
      toast.error(message, { id: 'invitation-accept', duration: 8000 });
    } finally {
      setSubmitting(false);
    }
  }

  const passwordError =
    fieldError === 'passwordRequired' || fieldError === 'passwordTooShort' ? fieldError : null;

  return (
    <form noValidate onSubmit={handleSubmit}>
      {formError ? (
        <div
          role="alert"
          className="mb-4 rounded-lg border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
        >
          {formError}
        </div>
      ) : null}
      <FieldGroup>
        <Field>
          <FieldLabel htmlFor="invitation-display-name">{t('invitation.displayName')}</FieldLabel>
          <Input
            id="invitation-display-name"
            name="displayName"
            autoComplete="name"
            className="focus-visible:border-brand focus-visible:ring-brand/30"
            value={displayName}
            onChange={(event) => setDisplayName(event.target.value)}
          />
          <FieldDescription>{t('invitation.displayNameHint')}</FieldDescription>
        </Field>
        <Field>
          <FieldLabel htmlFor="invitation-password">{t('invitation.password')}</FieldLabel>
          <PasswordInput
            id="invitation-password"
            name="password"
            autoComplete="new-password"
            className="focus-visible:border-brand focus-visible:ring-brand/30"
            showPasswordLabel={t('login.showPassword')}
            hidePasswordLabel={t('login.hidePassword')}
            value={password}
            onChange={(event) => {
              setPassword(event.target.value);
              if (passwordError) {
                setFieldError(null);
              }
            }}
            ref={passwordRef}
            aria-invalid={passwordError ? true : undefined}
            aria-describedby={passwordError ? 'invitation-password-error' : undefined}
            required
          />
          {passwordError ? (
            <FieldError id="invitation-password-error">
              {t(`invitation.${passwordError}`)}
            </FieldError>
          ) : (
            <FieldDescription>{t('invitation.passwordHint')}</FieldDescription>
          )}
        </Field>
        <Field>
          <FieldLabel htmlFor="invitation-password-confirm">
            {t('invitation.confirmPassword')}
          </FieldLabel>
          <PasswordInput
            id="invitation-password-confirm"
            name="confirmPassword"
            autoComplete="new-password"
            className="focus-visible:border-brand focus-visible:ring-brand/30"
            showPasswordLabel={t('login.showPassword')}
            hidePasswordLabel={t('login.hidePassword')}
            value={confirmPassword}
            onChange={(event) => {
              setConfirmPassword(event.target.value);
              if (fieldError === 'passwordMismatch') {
                setFieldError(null);
              }
            }}
            ref={confirmPasswordRef}
            aria-invalid={fieldError === 'passwordMismatch' ? true : undefined}
            aria-describedby={
              fieldError === 'passwordMismatch' ? 'invitation-confirm-error' : undefined
            }
            required
          />
          {fieldError === 'passwordMismatch' ? (
            <FieldError id="invitation-confirm-error">
              {t('invitation.passwordMismatch')}
            </FieldError>
          ) : null}
        </Field>
        <Field>
          <Button type="submit" variant="brand" className="w-full" disabled={submitting}>
            {submitting ? t('invitation.submitting') : t('invitation.submit')}
          </Button>
        </Field>
      </FieldGroup>
    </form>
  );
}
