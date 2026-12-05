import { useCallback, useEffect, useState, type FormEvent } from 'react';

import { useNavigate } from '@tanstack/react-router';

import { Loader2Icon, RefreshCwIcon } from 'lucide-react';

import type { BrainIdManagementLoginOptions } from '@brainid/authentication';
import {
  Button,
  Field,
  FieldGroup,
  FieldLabel,
  Input,
  toast
} from '@brainid/share-ui';

import { Brand } from '../../components/brand';
import { LocaleButton } from '../../components/locale-button';
import { useSession } from '../../context/session';
import { useI18n } from '../../i18n';
import { authClient } from '../../utils/client';
import { describeError } from '../../utils/errors';

type CaptchaImage = { state: string; image: string };
type Message<T> = { code: number; message?: string; data?: T };

const CAPTCHA_ENDPOINT = '/apis/brainid.tolim.cn/v1alpha1/captcha';

export function LoginPage() {
  const { t } = useI18n();
  const { session, setSession } = useSession();
  const navigate = useNavigate();
  const [options, setOptions] = useState<BrainIdManagementLoginOptions | null>(null);
  const [captchaImage, setCaptchaImage] = useState<CaptchaImage | null>(null);
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [captcha, setCaptcha] = useState('');
  const [otpCode, setOtpCode] = useState('');
  const [pendingToken, setPendingToken] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (session) {
      void navigate({ to: '/dashboard', replace: true });
    }
  }, [navigate, session]);

  useEffect(() => {
    void authClient
      .loginOptions()
      .then(setOptions)
      .catch((error) => {
        toast.error(describeError(error, t('login.signInFailed')), {
          id: 'login-options'
        });
      });
  }, [t]);

  const loadCaptcha = useCallback(async () => {
    if (!options) {
      return;
    }
    try {
      const response = await authClient.http.get<Message<CaptchaImage>>(CAPTCHA_ENDPOINT, {
        params: { captcha: options.captcha, state: options.state }
      });
      if (response.data.code === 0 && response.data.data) {
        setCaptchaImage(response.data.data);
        setCaptcha('');
      }
    } catch (error) {
      toast.error(describeError(error, t('login.signInFailed')), {
        id: 'login-captcha'
      });
    }
  }, [options, t]);

  useEffect(() => {
    void loadCaptcha();
  }, [loadCaptcha]);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting || !options) {
      return;
    }
    setSubmitting(true);
    try {
      const next = await authClient.signIn({
        username,
        password,
        captcha,
        state: captchaImage?.state ?? options.state,
        authType: 'normal'
      });
      if ((next.twoFactor ?? 0) > 0) {
        setPendingToken(next.accessToken ?? null);
        setOtpCode('');
        return;
      }
      setSession(next);
      await navigate({ to: '/dashboard', replace: true });
    } catch (error) {
      toast.error(describeError(error, t('login.signInFailed')), {
        id: 'login-submit',
        duration: 8000
      });
      await loadCaptcha();
    } finally {
      setSubmitting(false);
    }
  }

  async function completeMfa(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting || !pendingToken) {
      return;
    }
    setSubmitting(true);
    try {
      const next = await authClient.completeMfa({
        jwtToken: pendingToken,
        otpCaptcha: otpCode,
        authType: 'normal'
      });
      authClient.clear();
      setSession(next);
      await navigate({ to: '/dashboard', replace: true });
    } catch (error) {
      toast.error(describeError(error, t('login.signInFailed')), {
        id: 'login-mfa',
        duration: 8000
      });
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="flex min-h-svh flex-col bg-muted/40">
      <header className="flex items-center justify-between gap-4 px-6 py-5 lg:px-10">
        <Brand />
        <LocaleButton />
      </header>

      <main className="flex flex-1 items-start justify-center px-6 pb-20">
        <div className="w-full max-w-sm rounded-xl border border-border bg-card p-8 shadow-sm">
          <h1 className="text-center text-lg font-semibold">{t('login.title')}</h1>
          {options?.inst ? (
            <p className="mt-1 text-center text-xs text-muted-foreground">
              {options.inst.name}
            </p>
          ) : null}
          <form
            onSubmit={(event) => (pendingToken ? void completeMfa(event) : void submit(event))}
            className="mt-6 space-y-4"
          >
            <FieldGroup className="space-y-4">
              <Field>
                <FieldLabel htmlFor="mgpt-username">{t('login.username')}</FieldLabel>
                <Input
                  id="mgpt-username"
                  autoComplete="username"
                  value={username}
                  onChange={(event) => setUsername(event.target.value)}
                  required
                />
              </Field>
              <Field>
                <FieldLabel htmlFor="mgpt-password">{t('login.password')}</FieldLabel>
                <Input
                  id="mgpt-password"
                  type="password"
                  autoComplete="current-password"
                  value={password}
                  onChange={(event) => setPassword(event.target.value)}
                  required
                />
              </Field>
              {pendingToken ? (
                <Field>
                  <FieldLabel htmlFor="mgpt-otp">{t('login.captcha')}</FieldLabel>
                  <Input
                    id="mgpt-otp"
                    inputMode="numeric"
                    autoComplete="one-time-code"
                    value={otpCode}
                    onChange={(event) => setOtpCode(event.target.value)}
                    required
                  />
                </Field>
              ) : null}
              {options && options.captcha !== 'NONE' && !pendingToken ? (
                <Field>
                  <FieldLabel htmlFor="mgpt-captcha">{t('login.captcha')}</FieldLabel>
                  <div className="flex items-center gap-2">
                    <Input
                      id="mgpt-captcha"
                      value={captcha}
                      onChange={(event) => setCaptcha(event.target.value)}
                      required
                    />
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon"
                      aria-label={t('login.captchaRefresh')}
                      onClick={() => void loadCaptcha()}
                    >
                      <RefreshCwIcon className="size-4" />
                    </Button>
                  </div>
                  {captchaImage ? (
                    <img
                      src={captchaImage.image}
                      alt=""
                      className="mt-2 h-11 w-full rounded-md border border-border bg-white object-contain"
                    />
                  ) : null}
                </Field>
              ) : null}
            </FieldGroup>
            <Button type="submit" className="w-full" disabled={submitting}>
              {submitting ? <Loader2Icon className="size-4 animate-spin" /> : null}
              {pendingToken ? t('login.verify') : t('login.signIn')}
            </Button>
          </form>
        </div>
      </main>
    </div>
  );
}