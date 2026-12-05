import { useEffect, useRef } from 'react';

import { useNavigate } from '@tanstack/react-router';

import { Loader2Icon } from 'lucide-react';

import { Brand } from '../../components/brand';
import { LocaleButton } from '../../components/locale-button';
import { useSession } from '../../context/session';
import { useI18n } from '../../i18n';
import { buildSsoLoginUrl } from '../../utils/sso';

export function LoginPage() {
  const { t } = useI18n();
  const { session } = useSession();
  const navigate = useNavigate();
  const redirecting = useRef(false);
  const ssoLoginUrl = buildSsoLoginUrl();

  useEffect(() => {
    if (session) {
      void navigate({ to: '/dashboard', replace: true });
      return;
    }
    if (!ssoLoginUrl || redirecting.current) {
      return;
    }
    redirecting.current = true;
    window.location.replace(ssoLoginUrl);
  }, [navigate, session, ssoLoginUrl]);

  return (
    <div className="flex min-h-svh flex-col bg-muted/40">
      <header className="flex items-center justify-between gap-4 px-6 py-5 lg:px-10">
        <Brand />
        <LocaleButton />
      </header>

      <main className="flex flex-1 flex-col items-center justify-center gap-3 px-6 pb-20 text-center">
        {ssoLoginUrl ? (
          <>
            <Loader2Icon className="size-6 animate-spin text-muted-foreground" />
            <p className="text-sm text-muted-foreground">{t('login.redirecting')}</p>
          </>
        ) : (
          <p className="max-w-sm text-sm text-destructive">{t('login.ssoMissing')}</p>
        )}
      </main>
    </div>
  );
}
