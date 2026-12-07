import { Navigate, useNavigate, useRouterState } from '@tanstack/react-router';

import { Button } from '@brainid/share-ui';
import { ShieldCheckIcon } from 'lucide-react';

import { AuthPageHeader } from '../../components/auth-page-header';
import { OAuthShell } from '../../components/oauth-shell';
import { useSession } from '../../context/session';
import { useFinishLogin } from '../../hooks/use-finish-login';
import { useI18n } from '../../i18n';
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
        <AuthPageHeader
          icon={<ShieldCheckIcon className="size-6" />}
          title={t('mfa.title')}
          description={t('mfa.subtitle')}
        />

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
