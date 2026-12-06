import { useEffect, useRef } from 'react';

import { useNavigate } from '@tanstack/react-router';

import { Loader2Icon } from 'lucide-react';

import { AuthShell } from '../../components/auth-shell';
import { useSession } from '../../context/session';
import { useI18n } from '../../i18n';
import { buildOAuthLoginUrl } from '../../utils/oauth';

export function LoginPage() {
  const { t } = useI18n();
  const { session } = useSession();
  const navigate = useNavigate();
  const redirecting = useRef(false);
  const oauthLoginUrl = buildOAuthLoginUrl();

  useEffect(() => {
    if (session) {
      void navigate({ to: '/profile', replace: true });
      return;
    }
    if (!oauthLoginUrl || redirecting.current) {
      return;
    }
    redirecting.current = true;
    window.location.replace(oauthLoginUrl);
  }, [navigate, session, oauthLoginUrl]);

  return (
    <AuthShell>
      {oauthLoginUrl ? (
        <>
          <Loader2Icon className="size-6 animate-spin text-muted-foreground" />
          <p className="text-sm text-muted-foreground">{t('login.redirecting')}</p>
        </>
      ) : (
        <p className="max-w-sm text-sm text-destructive">{t('login.missing')}</p>
      )}
    </AuthShell>
  );
}
