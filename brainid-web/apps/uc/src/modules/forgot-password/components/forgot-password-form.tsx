import { Link } from '@tanstack/react-router';

import { Button, Field, FieldGroup, FieldLabel, Input, PasswordInput } from '@brainid/share-ui';

import { FormAlert } from '../../../components/form-alert';
import { brandInputClass } from '../../../components/form-styles';
import { useI18n } from '../../../i18n';
import type { ForgotPasswordController } from '../hooks/use-forgot-password';

type ForgotPasswordFormProps = {
  form: ForgotPasswordController;
};

export function ForgotPasswordForm({ form }: ForgotPasswordFormProps) {
  const { t } = useI18n();
  const {
    account,
    code,
    password,
    confirmPassword,
    sending,
    submitting,
    countdown,
    formError,
    setAccount,
    setCode,
    setPassword,
    setConfirmPassword,
    setFormError,
    sendCode,
    submit
  } = form;

  return (
    <form onSubmit={submit} className="w-full space-y-4 text-left">
      {formError ? <FormAlert message={formError} /> : null}
      <FieldGroup className="space-y-4">
        <Field>
          <FieldLabel htmlFor="forgot-account">{t('forgot.account')}</FieldLabel>
          <Input
            id="forgot-account"
            autoComplete="username"
            className={brandInputClass}
            value={account}
            onChange={(event) => setAccount(event.target.value)}
            required
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="forgot-code">{t('forgot.code')}</FieldLabel>
          <div className="flex gap-2">
            <Input
              id="forgot-code"
              inputMode="numeric"
              autoComplete="one-time-code"
              className={brandInputClass}
              value={code}
              onChange={(event) => setCode(event.target.value)}
              required
            />
            <Button
              type="button"
              variant="outline"
              disabled={sending || countdown > 0}
              onClick={sendCode}
            >
              {countdown > 0 ? `${countdown}s` : t('forgot.sendCode')}
            </Button>
          </div>
        </Field>
        <Field>
          <FieldLabel htmlFor="forgot-password">{t('forgot.newPassword')}</FieldLabel>
          <PasswordInput
            id="forgot-password"
            autoComplete="new-password"
            className={brandInputClass}
            showPasswordLabel={t('password.showPassword')}
            hidePasswordLabel={t('password.hidePassword')}
            value={password}
            onChange={(event) => {
              setPassword(event.target.value);
              setFormError('');
            }}
            required
            minLength={8}
          />
        </Field>
        <Field>
          <FieldLabel htmlFor="forgot-confirm">{t('forgot.confirmPassword')}</FieldLabel>
          <PasswordInput
            id="forgot-confirm"
            autoComplete="new-password"
            className={brandInputClass}
            showPasswordLabel={t('password.showPassword')}
            hidePasswordLabel={t('password.hidePassword')}
            value={confirmPassword}
            onChange={(event) => {
              setConfirmPassword(event.target.value);
              setFormError('');
            }}
            required
            minLength={8}
          />
        </Field>
      </FieldGroup>
      <Button type="submit" variant="brand" className="w-full" disabled={submitting}>
        {t('forgot.submit')}
      </Button>
      <p className="text-center text-xs text-muted-foreground">
        <Link to="/login" className="underline-offset-4 hover:underline">
          {t('forgot.backToLogin')}
        </Link>
      </p>
    </form>
  );
}
