import {
  useEffect,
  useRef,
  useState,
  type ChangeEvent,
  type FormEvent,
  type ReactNode
} from 'react';

import type { BrainIdSession } from '@brainid/authentication';
import {
  Button,
  Field,
  FieldDescription,
  FieldGroup,
  FieldLabel,
  Input,
  toast
} from '@brainid/share-ui';
import { ArrowLeftIcon, ImageUpIcon, KeyRoundIcon, MailIcon, ScanFaceIcon } from 'lucide-react';

import { GsapReveal } from '../../components/gsap-reveal';
import { i18n, useI18n } from '../../i18n';
import { localizeError } from '../../utils/errors';
import {
  FACE_IMAGE_MAX_BYTES,
  faceImageBase64,
  requestEmailOtp,
  requestMagicLink,
  verifyEmailOtp,
  verifyFaceLogin
} from '../../utils/passwordless';

type AlternativeMethod = 'magic' | 'email-otp' | 'face';

type AlternativeMethodsProps = {
  onLogin: (session: BrainIdSession) => void;
  children: ReactNode;
};

const EMAIL_OTP_PATTERN = /^\d{6}$/;

function useCooldown() {
  const [cooldown, setCooldown] = useState(0);

  useEffect(() => {
    if (cooldown <= 0) {
      return;
    }
    const timer = window.setTimeout(() => setCooldown((value) => value - 1), 1000);
    return () => window.clearTimeout(timer);
  }, [cooldown]);

  return [cooldown, setCooldown] as const;
}

function PanelHeader({ title, hint, onBack }: { title: string; hint: string; onBack: () => void }) {
  const { t } = useI18n();

  return (
    <div className="space-y-2">
      <Button type="button" variant="ghost" size="sm" className="-ml-2" onClick={onBack}>
        <ArrowLeftIcon className="size-4" aria-hidden />
        {t('login.backToSignIn')}
      </Button>
      <div className="space-y-1">
        <h2 className="text-sm font-semibold">{title}</h2>
        <p className="text-xs text-muted-foreground">{hint}</p>
      </div>
    </div>
  );
}

function FormError({ message }: { message: string }) {
  return (
    <div
      role="alert"
      className="mb-4 rounded-lg border border-destructive/30 bg-destructive/10 px-3 py-2 text-sm text-destructive"
    >
      {message}
    </div>
  );
}

function AccountField({
  id,
  value,
  onChange
}: {
  id: string;
  value: string;
  onChange: (value: string) => void;
}) {
  const { t } = useI18n();

  return (
    <Field>
      <FieldLabel htmlFor={id}>{t('login.emailOrUsername')}</FieldLabel>
      <Input
        id={id}
        name="account"
        type="text"
        autoComplete="username"
        placeholder={t('login.emailOrUsernamePlaceholder')}
        className="focus-visible:border-brand focus-visible:ring-brand/30"
        value={value}
        onChange={(event) => onChange(event.target.value)}
        required
      />
    </Field>
  );
}

function MagicLinkPanel({ onBack }: { onBack: () => void }) {
  const { t } = useI18n();
  const [account, setAccount] = useState('');
  const [sending, setSending] = useState(false);
  const [sent, setSent] = useState(false);
  const [error, setError] = useState('');
  const [cooldown, setCooldown] = useCooldown();

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (sending || cooldown > 0) {
      return;
    }
    const value = account.trim();
    if (!value) {
      const message = i18n.t('login.accountRequired');
      setError(message);
      toast.error(message, { id: 'login-magic' });
      return;
    }
    setSending(true);
    setError('');
    try {
      await requestMagicLink(value);
      setSent(true);
      setCooldown(60);
      toast.success(i18n.t('login.magicSent'), { id: 'login-magic' });
    } catch (requestError) {
      const message = localizeError(requestError, i18n.t('login.magicFailed'), (key) =>
        i18n.t(key)
      );
      setError(message);
      toast.error(message, { id: 'login-magic' });
    } finally {
      setSending(false);
    }
  }

  return (
    <div className="mt-6 space-y-4">
      <PanelHeader title={t('login.magicTitle')} hint={t('login.magicHint')} onBack={onBack} />
      <form noValidate onSubmit={handleSubmit}>
        {error ? <FormError message={error} /> : null}
        <FieldGroup>
          <AccountField
            id="magic-account"
            value={account}
            onChange={(value) => {
              setAccount(value);
              setError('');
            }}
          />
          {sent ? (
            <p className="rounded-lg bg-muted px-3 py-2 text-sm text-muted-foreground">
              {t('login.magicSent')}
            </p>
          ) : null}
          <Field>
            <Button
              type="submit"
              variant="brand"
              className="w-full"
              disabled={sending || cooldown > 0}
            >
              {sending
                ? t('login.magicSubmitting')
                : cooldown > 0
                  ? t('login.resendIn', { seconds: cooldown })
                  : t('login.magicSubmit')}
            </Button>
          </Field>
        </FieldGroup>
      </form>
    </div>
  );
}

function EmailOtpPanel({
  onBack,
  onLogin
}: {
  onBack: () => void;
  onLogin: (session: BrainIdSession) => void;
}) {
  const { t } = useI18n();
  const [account, setAccount] = useState('');
  const [code, setCode] = useState('');
  const [sending, setSending] = useState(false);
  const [verifying, setVerifying] = useState(false);
  const [codeSent, setCodeSent] = useState(false);
  const [error, setError] = useState('');
  const [cooldown, setCooldown] = useCooldown();

  async function sendCode() {
    if (sending || cooldown > 0) {
      return;
    }
    const value = account.trim();
    if (!value) {
      const message = i18n.t('login.accountRequired');
      setError(message);
      toast.error(message, { id: 'login-email-otp' });
      return;
    }
    setSending(true);
    setError('');
    try {
      await requestEmailOtp(value);
      setCodeSent(true);
      setCooldown(60);
      toast.success(i18n.t('login.emailOtpSent'), { id: 'login-email-otp' });
    } catch (requestError) {
      const message = localizeError(requestError, i18n.t('login.emailOtpFailed'), (key) =>
        i18n.t(key)
      );
      setError(message);
      toast.error(message, { id: 'login-email-otp' });
    } finally {
      setSending(false);
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (verifying) {
      return;
    }
    const value = account.trim();
    if (!value) {
      const message = i18n.t('login.accountRequired');
      setError(message);
      toast.error(message, { id: 'login-email-otp' });
      return;
    }
    const trimmedCode = code.trim();
    if (!EMAIL_OTP_PATTERN.test(trimmedCode)) {
      const message = i18n.t(trimmedCode ? 'login.codeFormat' : 'login.codeRequired');
      setError(message);
      toast.error(message, { id: 'login-email-otp' });
      return;
    }
    setVerifying(true);
    setError('');
    try {
      const session = await verifyEmailOtp(value, trimmedCode);
      onLogin(session);
    } catch (verifyError) {
      const message = localizeError(verifyError, i18n.t('login.emailOtpFailed'), (key) =>
        i18n.t(key)
      );
      setError(message);
      toast.error(message, { id: 'login-email-otp', duration: 8000 });
    } finally {
      setVerifying(false);
    }
  }

  return (
    <div className="mt-6 space-y-4">
      <PanelHeader
        title={t('login.emailOtpTitle')}
        hint={t('login.emailOtpHint')}
        onBack={onBack}
      />
      <form noValidate onSubmit={handleSubmit}>
        {error ? <FormError message={error} /> : null}
        <FieldGroup>
          <AccountField
            id="email-otp-account"
            value={account}
            onChange={(value) => {
              setAccount(value);
              setError('');
            }}
          />
          <Field>
            <FieldLabel htmlFor="email-otp-code">{t('login.code')}</FieldLabel>
            <div className="flex items-center gap-2">
              <Input
                id="email-otp-code"
                name="code"
                inputMode="numeric"
                autoComplete="one-time-code"
                className="focus-visible:border-brand focus-visible:ring-brand/30"
                value={code}
                onChange={(event) => {
                  setCode(event.target.value);
                  setError('');
                }}
                maxLength={6}
                required
              />
              <Button
                type="button"
                variant="outline"
                className="shrink-0"
                disabled={sending || cooldown > 0}
                onClick={() => void sendCode()}
              >
                {sending
                  ? t('common.loading')
                  : cooldown > 0
                    ? t('login.resendIn', { seconds: cooldown })
                    : t('login.getCode')}
              </Button>
            </div>
            {codeSent ? <FieldDescription>{t('login.emailOtpSent')}</FieldDescription> : null}
          </Field>
          <Field>
            <Button type="submit" variant="brand" className="w-full" disabled={verifying}>
              {verifying ? t('login.emailOtpVerifying') : t('login.emailOtpSubmit')}
            </Button>
          </Field>
        </FieldGroup>
      </form>
    </div>
  );
}

function FaceLoginPanel({
  onBack,
  onLogin
}: {
  onBack: () => void;
  onLogin: (session: BrainIdSession) => void;
}) {
  const { t } = useI18n();
  const [username, setUsername] = useState('');
  const [image, setImage] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const fileRef = useRef<HTMLInputElement>(null);

  function handleFileChange(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    event.target.value = '';
    if (!file) {
      return;
    }
    if (!file.type.startsWith('image/')) {
      toast.error(i18n.t('login.faceImageInvalid'), { id: 'login-face' });
      return;
    }
    if (file.size > FACE_IMAGE_MAX_BYTES) {
      toast.error(i18n.t('login.faceImageTooLarge'), { id: 'login-face' });
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        setImage(reader.result);
        setError('');
      }
    };
    reader.onerror = () => toast.error(i18n.t('login.faceImageInvalid'), { id: 'login-face' });
    reader.readAsDataURL(file);
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) {
      return;
    }
    const value = username.trim();
    if (!value) {
      const message = i18n.t('login.accountRequired');
      setError(message);
      toast.error(message, { id: 'login-face' });
      return;
    }
    if (!image) {
      const message = i18n.t('login.faceImageRequired');
      setError(message);
      toast.error(message, { id: 'login-face' });
      return;
    }
    setSubmitting(true);
    setError('');
    try {
      const session = await verifyFaceLogin(value, faceImageBase64(image));
      onLogin(session);
    } catch (verifyError) {
      const message = localizeError(verifyError, i18n.t('login.faceFailed'), (key) => i18n.t(key));
      setError(message);
      toast.error(message, { id: 'login-face', duration: 8000 });
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="mt-6 space-y-4">
      <PanelHeader title={t('login.faceTitle')} hint={t('login.faceHint')} onBack={onBack} />
      <form noValidate onSubmit={handleSubmit}>
        {error ? <FormError message={error} /> : null}
        <FieldGroup>
          <Field>
            <FieldLabel htmlFor="face-username">{t('login.faceUsername')}</FieldLabel>
            <Input
              id="face-username"
              name="username"
              type="text"
              autoComplete="username"
              className="focus-visible:border-brand focus-visible:ring-brand/30"
              value={username}
              onChange={(event) => {
                setUsername(event.target.value);
                setError('');
              }}
              required
            />
          </Field>
          <Field>
            <FieldLabel htmlFor="face-image">{t('login.faceImage')}</FieldLabel>
            <input
              id="face-image"
              ref={fileRef}
              type="file"
              accept="image/*"
              className="sr-only"
              onChange={handleFileChange}
            />
            {image ? (
              <img
                src={image}
                alt={t('login.faceImage')}
                className="size-28 rounded-xl border object-cover"
              />
            ) : null}
            <div className="flex items-center gap-2">
              <Button
                type="button"
                variant="outline"
                className="shrink-0"
                onClick={() => fileRef.current?.click()}
              >
                <ImageUpIcon className="size-4" aria-hidden />
                {image ? t('login.faceChangeImage') : t('login.faceChooseImage')}
              </Button>
              <FieldDescription>{t('login.faceImageHint')}</FieldDescription>
            </div>
          </Field>
          <Field>
            <Button type="submit" variant="brand" className="w-full" disabled={submitting}>
              {submitting ? t('login.faceSubmitting') : t('login.faceSubmit')}
            </Button>
          </Field>
        </FieldGroup>
      </form>
    </div>
  );
}

export function AlternativeMethods({ onLogin, children }: AlternativeMethodsProps) {
  const { t } = useI18n();
  const [method, setMethod] = useState<AlternativeMethod | null>(null);

  if (method === 'magic') {
    return (
      <GsapReveal from={{ opacity: 0, x: 16 }}>
        <MagicLinkPanel onBack={() => setMethod(null)} />
      </GsapReveal>
    );
  }
  if (method === 'email-otp') {
    return (
      <GsapReveal from={{ opacity: 0, x: 16 }}>
        <EmailOtpPanel onBack={() => setMethod(null)} onLogin={onLogin} />
      </GsapReveal>
    );
  }
  if (method === 'face') {
    return (
      <GsapReveal from={{ opacity: 0, x: 16 }}>
        <FaceLoginPanel onBack={() => setMethod(null)} onLogin={onLogin} />
      </GsapReveal>
    );
  }

  return (
    <>
      {children}
      <div className="mt-6">
        <div className="flex items-center gap-3">
          <span className="h-px flex-1 bg-border" />
          <span className="text-xs font-medium text-muted-foreground">
            {t('login.passwordless')}
          </span>
          <span className="h-px flex-1 bg-border" />
        </div>
        <div className="mt-4 grid gap-2 sm:grid-cols-3">
          <Button type="button" variant="outline" onClick={() => setMethod('magic')}>
            <MailIcon className="size-4" aria-hidden />
            {t('login.magicLink')}
          </Button>
          <Button type="button" variant="outline" onClick={() => setMethod('email-otp')}>
            <KeyRoundIcon className="size-4" aria-hidden />
            {t('login.emailOtp')}
          </Button>
          <Button type="button" variant="outline" onClick={() => setMethod('face')}>
            <ScanFaceIcon className="size-4" aria-hidden />
            {t('login.face')}
          </Button>
        </div>
      </div>
    </>
  );
}
