import { Navigate, useNavigate, useRouterState } from '@tanstack/react-router';

import { Button } from '@brainid/share-ui';
import { ShieldCheckIcon } from 'lucide-react';

import { OAuthShell } from '../../components/oauth-shell';
import { useSession } from '../../context/session';
import { useFinishLogin } from '../../hooks/use-finish-login';
import { useI18n } from '../../i18n';
import { authClient } from '../../utils/client';
import { MfaForm } from './components/mfa-form';
import { methodMessage } from './model';

export function MfaPage() {
  const { t } = useI18n();
  const navigate = useNavigate();
  const pathname = useRouterState({ select: (state) => state.location.pathname });
  const { pendingMfa, clear } = useSession();
  const finishLogin = useFinishLogin();

  if (!pendingMfa) {
    return pathname === '/login/mfa' ? <Navigate to="/login" search={true} replace /> : null;
  }

  return (
    <OAuthShell>
      <div className="space-y-6">
        <div className="flex flex-col items-center gap-3 text-center">
          <span className="grid size-12 place-items-center rounded-2xl bg-brand-soft text-brand">
            <ShieldCheckIcon className="size-6" />
          </span>
          <div className="space-y-1">
            <h1 className="text-xl font-semibold">{t('mfa.title')}</h1>
            <p className="text-sm text-muted-foreground">{t('mfa.subtitle')}</p>
          </div>
        </div>

        <div className="space-y-1 rounded-lg bg-muted px-3 py-2 text-center">
          <p className="text-sm text-muted-foreground">{methodMessage(pendingMfa.twoFactor, t)}</p>
          <p className="text-xs text-muted-foreground">{t('mfa.recoveryHint')}</p>
        </div>

        <MfaForm pendingMfa={pendingMfa} onLogin={(session) => void finishLogin(session)} />

        <Button
          type="button"
          variant="ghost"
          className="w-full"
          onClick={() => {
            authClient.clear();
            clear();
            navigate({ to: '/login', search: true, replace: true });
          }}
        >
          {t('mfa.back')}
        </Button>
      </div>
    </OAuthShell>
  );
}
