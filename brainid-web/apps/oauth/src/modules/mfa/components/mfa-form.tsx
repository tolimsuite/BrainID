import type { BrainIdSession } from '@brainid/authentication';
import { Button, Field, FieldError, FieldGroup, FieldLabel, Input } from '@brainid/share-ui';

import type { PendingMfa } from '../../../context/session';
import { useI18n } from '../../../i18n';
import { useMfaForm } from '../hooks/use-mfa-form';

type MfaFormProps = {
  pendingMfa: PendingMfa;
  onLogin: (session: BrainIdSession) => void;
};

export function MfaForm({ pendingMfa, onLogin }: MfaFormProps) {
  const { t } = useI18n();
  const {
    code,
    fieldError,
    formError,
    submitting,
    codeRef,
    setCode,
    setFormError,
    setFieldError,
    handleSubmit
  } = useMfaForm({ pendingMfa, onLogin });

  return (
    <form className="space-y-4" noValidate onSubmit={handleSubmit}>
      {formError ? (
        <div
          role="alert"
          className="rounded-lg border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
        >
          {formError}
        </div>
      ) : null}
      <FieldGroup>
        <Field>
          <FieldLabel htmlFor="otp">{t('mfa.code')}</FieldLabel>
          <Input
            id="otp"
            name="otp"
            inputMode="numeric"
            autoComplete="one-time-code"
            autoFocus
            maxLength={6}
            value={code}
            onChange={(event) => {
              setCode(event.target.value);
              setFormError('');
              if (fieldError) {
                setFieldError('');
              }
            }}
            ref={codeRef}
            aria-invalid={fieldError ? true : undefined}
            aria-describedby={fieldError ? 'mfa-code-error' : undefined}
            required
          />
          {fieldError ? <FieldError id="mfa-code-error">{fieldError}</FieldError> : null}
        </Field>

        <Field>
          <Button type="submit" variant="brand" className="w-full" disabled={submitting}>
            {submitting ? t('mfa.submitting') : t('mfa.submit')}
          </Button>
        </Field>
      </FieldGroup>
    </form>
  );
}
