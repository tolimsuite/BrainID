import { useNavigate } from '@tanstack/react-router';

import type { BrainIdSession } from '@brainid/authentication';
import { Button } from '@brainid/share-ui';

import { useI18n } from '../i18n';

export function LoginSuccess({ session }: { session: BrainIdSession }) {
  const { t } = useI18n();
  const navigate = useNavigate();
  const name = session.user.displayName || session.user.username || session.user.email || '';

  return (
    <div className="space-y-5 text-center">
      <div className="space-y-2">
        <h1 className="text-xl font-semibold">{t('login.successTitle')}</h1>
        <p className="text-sm text-muted-foreground">
          {name ? `${name} · ` : ''}
          {t('login.successSubtitle')}
        </p>
      </div>
      <Button
        type="button"
        variant="outline"
        className="w-full"
        onClick={() => navigate({ to: '/logout' })}
      >
        {t('login.logout')}
      </Button>
    </div>
  );
}
