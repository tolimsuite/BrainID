import { useEffect, useMemo, useRef, useState, type FormEvent } from 'react';

import { useNavigate, useRouterState } from '@tanstack/react-router';

import type { AcceptedAccount, InvitationValidation } from '@brainid/authentication';
import {
  Button,
  Field,
  FieldDescription,
  FieldError,
  FieldGroup,
  FieldLabel,
  Input,
  PasswordInput,
  Skeleton,
  toast
} from '@brainid/share-ui';
import { CircleCheckIcon, CircleXIcon, MailCheckIcon } from 'lucide-react';

import { OAuthShell } from '../../components/oauth-shell';
import { i18n, useI18n } from '../../i18n';
import { authClient } from '../../utils/client';
import { localizeError } from '../../utils/errors';
import {
  readInvitationToken,
  validateInvitationForm,
  type InvitationFormErrorKey
} from '../../utils/invitation';

type InvitationStage = 'loading' | 'invalid' | 'error' | 'form' | 'success';

function formatExpiry(value: string | undefined, locale: string): string {
  if (!value) {
    return '';
  }
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return '';
  }
  return new Intl.DateTimeFormat(locale, { dateStyle: 'medium', timeStyle: 'short' }).format(date);
}

export function InvitationPage() {
  const { t, locale } = useI18n();
  const navigate = useNavigate();
  const searchStr = useRouterState({ select: (state) => state.location.searchStr });
  const token = useMemo(() => readInvitationToken(searchStr), [searchStr]);

  const [stage, setStage] = useState<InvitationStage>('loading');
  const [validation, setValidation] = useState<InvitationValidation | null>(null);
  const [loadError, setLoadError] = useState('');
  const [reloadNonce, setReloadNonce] = useState(0);
  const [displayName, setDisplayName] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [fieldError, setFieldError] = useState<InvitationFormErrorKey | null>(null);
  const [formError, setFormError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [accepted, setAccepted] = useState<AcceptedAccount | null>(null);
  const passwordRef = useRef<HTMLInputElement>(null);
  const confirmPasswordRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (!token) {
      setStage('invalid');
      return undefined;
    }
    let cancelled = false;
    setStage('loading');
    setLoadError('');

    void authClient
      .validateInvitation(token)
      .then((result) => {
        if (cancelled) {
          return;
        }
        if (!result.valid) {
          setStage('invalid');
          return;
        }
        setValidation(result);
        setStage('form');
      })
      .catch((error) => {
        if (cancelled) {
          return;
        }
        const message = localizeError(error, i18n.t('invitation.loadFailed'), (key) => i18n.t(key));
        setLoadError(message);
        setStage('error');
        toast.error(message, { id: 'invitation-load', duration: 8000 });
      });

    return () => {
      cancelled = true;
    };
  }, [token, reloadNonce]);

  function backToSignIn() {
    navigate({ to: '/login', replace: true });
  }

  function goToSignIn() {
    const account = accepted?.username || accepted?.email || '';
    navigate({ to: '/login', search: account ? { account } : {} });
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    if (!token) {
      setStage('invalid');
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
      setAccepted(account);
      setStage('success');
      toast.success(t('invitation.successTitle'), { id: 'invitation-accept' });
    } catch (acceptError) {
      const message = localizeError(acceptError, t('invitation.failed'), t);
      setFormError(message);
      toast.error(message, { id: 'invitation-accept', duration: 8000 });
    } finally {
      setSubmitting(false);
    }
  }

  const expires = formatExpiry(validation?.expires, locale);

  function renderHeader() {
    return (
      <div className="flex flex-col items-center gap-3 text-center">
        <span className="grid size-12 place-items-center rounded-2xl bg-brand-soft text-brand">
          <MailCheckIcon className="size-6" />
        </span>
        <div className="space-y-1">
          <h1 className="text-xl font-semibold">{t('invitation.title')}</h1>
          <p className="text-sm text-muted-foreground">{t('invitation.subtitle')}</p>
        </div>
      </div>
    );
  }

  if (stage === 'loading') {
    return (
      <OAuthShell>
        <div className="space-y-6">
          {renderHeader()}
          <Skeleton className="h-16 w-full" />
          <Skeleton className="h-9 w-full" />
          <Skeleton className="h-9 w-full" />
          <Skeleton className="h-9 w-full" />
        </div>
      </OAuthShell>
    );
  }

  if (stage === 'invalid') {
    return (
      <OAuthShell>
        <div className="space-y-6">
          <div className="flex flex-col items-center gap-3 text-center">
            <span className="grid size-12 place-items-center rounded-full bg-destructive/10 text-destructive">
              <CircleXIcon className="size-6" />
            </span>
            <div className="space-y-1">
              <h1 className="text-xl font-semibold">{t('invitation.invalidTitle')}</h1>
              <p className="text-sm text-muted-foreground">{t('invitation.invalid')}</p>
            </div>
          </div>
          <Button type="button" variant="brand" className="w-full" onClick={backToSignIn}>
            {t('invitation.backToSignIn')}
          </Button>
        </div>
      </OAuthShell>
    );
  }

  if (stage === 'error') {
    return (
      <OAuthShell>
        <div className="space-y-6">
          <div className="flex flex-col items-center gap-3 text-center">
            <span className="grid size-12 place-items-center rounded-full bg-destructive/10 text-destructive">
              <CircleXIcon className="size-6" />
            </span>
            <div className="space-y-1">
              <h1 className="text-xl font-semibold">{t('invitation.invalidTitle')}</h1>
              <p className="text-sm text-muted-foreground">{loadError}</p>
            </div>
          </div>
          <div className="space-y-2">
            <Button
              type="button"
              variant="brand"
              className="w-full"
              onClick={() => setReloadNonce((value) => value + 1)}
            >
              {t('common.retry')}
            </Button>
            <Button type="button" variant="ghost" className="w-full" onClick={backToSignIn}>
              {t('invitation.backToSignIn')}
            </Button>
          </div>
        </div>
      </OAuthShell>
    );
  }

  if (stage === 'success') {
    return (
      <OAuthShell>
        <div className="space-y-6">
          <div className="flex flex-col items-center gap-3 text-center">
            <span className="grid size-12 place-items-center rounded-full bg-emerald-500/10 text-emerald-600 dark:text-emerald-400">
              <CircleCheckIcon className="size-6" />
            </span>
            <div className="space-y-1">
              <h1 className="text-xl font-semibold">{t('invitation.successTitle')}</h1>
              <p className="text-sm text-muted-foreground">{t('invitation.successHint')}</p>
            </div>
          </div>
          {accepted?.username || accepted?.email ? (
            <div className="rounded-lg bg-muted px-3 py-2 text-center text-sm">
              {accepted.username || accepted.email}
            </div>
          ) : null}
          <Button type="button" variant="brand" className="w-full" onClick={goToSignIn}>
            {t('invitation.goToSignIn')}
          </Button>
        </div>
      </OAuthShell>
    );
  }

  const passwordError =
    fieldError === 'passwordRequired' || fieldError === 'passwordTooShort' ? fieldError : null;

  return (
    <OAuthShell>
      <div className="space-y-6">
        {renderHeader()}

        <div className="space-y-2 rounded-lg bg-muted px-4 py-3 text-sm">
          {validation?.orgName ? (
            <div className="flex items-center justify-between gap-3">
              <span className="text-muted-foreground">{t('invitation.orgLabel')}</span>
              <span className="min-w-0 truncate font-medium">{validation.orgName}</span>
            </div>
          ) : null}
          {validation?.email ? (
            <div className="flex items-center justify-between gap-3">
              <span className="text-muted-foreground">{t('invitation.emailLabel')}</span>
              <span className="min-w-0 truncate font-medium">{validation.email}</span>
            </div>
          ) : null}
          {expires ? (
            <div className="flex items-center justify-between gap-3">
              <span className="text-muted-foreground">{t('invitation.expiresLabel')}</span>
              <span className="min-w-0 truncate font-medium">{expires}</span>
            </div>
          ) : null}
        </div>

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
              <FieldLabel htmlFor="invitation-display-name">
                {t('invitation.displayName')}
              </FieldLabel>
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

        <Button type="button" variant="ghost" className="w-full" onClick={backToSignIn}>
          {t('invitation.backToSignIn')}
        </Button>
      </div>
    </OAuthShell>
  );
}
