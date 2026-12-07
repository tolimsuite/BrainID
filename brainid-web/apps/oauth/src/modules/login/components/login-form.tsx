import type { BrainIdLoginOptions } from '@brainid/authentication';
import {
  Button,
  Checkbox,
  Field,
  FieldError,
  FieldGroup,
  FieldLabel,
  Input,
  PasswordInput,
  Skeleton
} from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import { ucHomeUrl } from '../../../utils/uc';
import { captchaEnabled, type LoginTab } from '../model';
import type { LoginFormController } from '../hooks/use-login-form';

const inputClass = 'focus-visible:border-brand focus-visible:ring-brand/30';

type LoginFormProps = {
  mode: LoginTab;
  options: BrainIdLoginOptions | null;
  form: LoginFormController;
  captchaImage: string;
  onRefreshCaptcha: () => void;
};

export function LoginForm({ mode, options, form, captchaImage, onRefreshCaptcha }: LoginFormProps) {
  const { t } = useI18n();
  const {
    username,
    password,
    otpCode,
    captcha,
    rememberMe,
    sendingCode,
    submitting,
    formError,
    fieldError,
    codeCooldown,
    identifierRef,
    passwordRef,
    otpRef,
    setUsername,
    setPassword,
    setOtpCode,
    setCaptcha,
    setRememberMe,
    setFormError,
    setFieldError,
    sendMobileCode,
    handleSubmit
  } = form;

  const label =
    mode === 'account'
      ? t('login.username')
      : mode === 'email'
        ? t('login.tabEmail')
        : t('login.tabPhone');
  const placeholder =
    mode === 'account'
      ? t('login.accountPlaceholder')
      : mode === 'email'
        ? t('login.emailPlaceholder')
        : t('login.phonePlaceholder');
  const type = mode === 'email' ? 'email' : mode === 'phone' ? 'tel' : 'text';
  const autoComplete = mode === 'email' ? 'email' : mode === 'phone' ? 'tel' : 'username';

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
          <FieldLabel htmlFor="identifier">{label}</FieldLabel>
          <Input
            id="identifier"
            name="identifier"
            type={type}
            autoComplete={autoComplete}
            placeholder={placeholder}
            className={inputClass}
            value={username}
            onChange={(event) => {
              setUsername(event.target.value);
              setFormError('');
              if (fieldError?.field === 'identifier') {
                setFieldError(null);
              }
            }}
            ref={identifierRef}
            aria-invalid={fieldError?.field === 'identifier' ? true : undefined}
            aria-describedby={
              fieldError?.field === 'identifier' ? 'login-identifier-error' : undefined
            }
            required
          />
          {fieldError?.field === 'identifier' ? (
            <FieldError id="login-identifier-error">{fieldError.message}</FieldError>
          ) : null}
        </Field>

        {mode === 'phone' ? (
          <Field>
            <FieldLabel htmlFor="otp">{t('login.code')}</FieldLabel>
            <div className="flex items-center gap-2">
              <Input
                id="otp"
                name="otp"
                inputMode="numeric"
                autoComplete="one-time-code"
                className={inputClass}
                value={otpCode}
                onChange={(event) => {
                  setOtpCode(event.target.value);
                  setFormError('');
                  if (fieldError?.field === 'otp') {
                    setFieldError(null);
                  }
                }}
                maxLength={6}
                ref={otpRef}
                aria-invalid={fieldError?.field === 'otp' ? true : undefined}
                aria-describedby={fieldError?.field === 'otp' ? 'login-otp-error' : undefined}
                required
              />
              <Button
                type="button"
                variant="outline"
                className="shrink-0"
                disabled={sendingCode || codeCooldown > 0}
                onClick={() => void sendMobileCode()}
              >
                {sendingCode
                  ? t('common.loading')
                  : codeCooldown > 0
                    ? t('login.resendIn', { seconds: codeCooldown })
                    : t('login.getCode')}
              </Button>
            </div>
            {fieldError?.field === 'otp' ? (
              <FieldError id="login-otp-error">{fieldError.message}</FieldError>
            ) : null}
          </Field>
        ) : (
          <Field>
            <div className="flex items-center justify-between">
              <FieldLabel htmlFor="password">{t('login.password')}</FieldLabel>
              <a
                href={`${ucHomeUrl()}forgot-password`}
                className="text-xs text-muted-foreground underline-offset-4 transition-colors duration-[var(--motion-duration-fast)] hover:text-brand hover:underline"
              >
                {t('login.forgotPassword')}
              </a>
            </div>
            <PasswordInput
              id="password"
              name="password"
              autoComplete="current-password"
              className={inputClass}
              showPasswordLabel={t('login.showPassword')}
              hidePasswordLabel={t('login.hidePassword')}
              value={password}
              onChange={(event) => {
                setPassword(event.target.value);
                setFormError('');
                if (fieldError?.field === 'password') {
                  setFieldError(null);
                }
              }}
              ref={passwordRef}
              aria-invalid={fieldError?.field === 'password' ? true : undefined}
              aria-describedby={
                fieldError?.field === 'password' ? 'login-password-error' : undefined
              }
              required
            />
            {fieldError?.field === 'password' ? (
              <FieldError id="login-password-error">{fieldError.message}</FieldError>
            ) : null}
          </Field>
        )}

        {mode !== 'phone' && captchaEnabled(options) ? (
          <Field>
            <FieldLabel htmlFor="captcha">{t('login.captcha')}</FieldLabel>
            <div className="flex items-center gap-2">
              <Input
                id="captcha"
                name="captcha"
                autoComplete="off"
                className={inputClass}
                value={captcha}
                onChange={(event) => setCaptcha(event.target.value)}
                required
              />
              <Button
                type="button"
                variant="outline"
                className="h-9 w-24 shrink-0 overflow-hidden p-0"
                aria-label={t('login.captchaRefresh')}
                title={t('login.captchaRefresh')}
                onClick={onRefreshCaptcha}
              >
                {captchaImage ? (
                  <img
                    src={captchaImage}
                    alt={t('login.captcha')}
                    className="h-full w-full object-cover"
                  />
                ) : (
                  <Skeleton className="h-full w-full" />
                )}
              </Button>
            </div>
          </Field>
        ) : null}

        <Field orientation="horizontal" className="items-center">
          <Checkbox
            id="rememberMe"
            checked={rememberMe}
            onCheckedChange={(value) => setRememberMe(value === true)}
          />
          <FieldLabel htmlFor="rememberMe">{t('login.rememberMe')}</FieldLabel>
        </Field>

        <Field>
          <Button type="submit" variant="brand" className="w-full" disabled={submitting}>
            {submitting ? t('login.submitting') : t('login.submit')}
          </Button>
        </Field>
      </FieldGroup>
    </form>
  );
}
