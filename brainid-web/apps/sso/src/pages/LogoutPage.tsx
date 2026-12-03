import { useEffect, useRef, useState } from 'react';

import { useNavigate } from 'react-router';

import { Button, Skeleton } from '@brainid/share-ui';

import { authClient } from '../auth/client';
import { useSession } from '../auth/session';
import { AuthShell } from '../components/auth-shell';
import { ErrorAlert } from '../components/error-alert';
import { i18n, useI18n } from '../i18n';

export function LogoutPage() {
  const { t } = useI18n();
  const { session, clear } = useSession();
  const navigate = useNavigate();
  const started = useRef(false);
  const [done, setDone] = useState(false);
  const [warning, setWarning] = useState('');

  useEffect(() => {
    if (started.current) {
      return;
    }
    started.current = true;

    void (async () => {
      let failed = false;
      if (session) {
        try {
          await authClient.logout();
        } catch {
          failed = true;
        }
      }
      clear();
      setWarning(failed ? i18n.t('logout.failed') : '');
      setDone(true);
    })();
  }, [clear, session]);

  return (
    <AuthShell>
      <div className="space-y-4">
        {done ? (
          <>
            <h1 className="text-xl font-semibold">{t('logout.done')}</h1>
            <ErrorAlert message={warning} />
            <Button className="w-full" onClick={() => navigate('/login', { replace: true })}>
              {t('logout.back')}
            </Button>
          </>
        ) : (
          <>
            <p className="text-sm text-muted-foreground">{t('logout.processing')}</p>
            <Skeleton className="h-9 w-full" />
          </>
        )}
      </div>
    </AuthShell>
  );
}
