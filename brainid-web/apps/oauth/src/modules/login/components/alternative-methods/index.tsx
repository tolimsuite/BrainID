import { useState, type ReactNode } from 'react';

import type { BrainIdSession } from '@brainid/authentication';
import { Button } from '@brainid/share-ui';
import { KeyRoundIcon, MailIcon, ScanFaceIcon } from 'lucide-react';

import { GsapReveal } from '../../../../components/gsap-reveal';
import { useI18n } from '../../../../i18n';
import { EmailOtpPanel } from './email-otp-panel';
import { FaceLoginPanel } from './face-login-panel';
import { MagicLinkPanel } from './magic-link-panel';

type AlternativeMethod = 'magic' | 'email-otp' | 'face';

type AlternativeMethodsProps = {
  onLogin: (session: BrainIdSession) => void;
  children: ReactNode;
};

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
