import { useNavigate } from '@tanstack/react-router';

import type { BrainIdSession } from '@brainid/authentication';
import { Button } from '@brainid/share-ui';
import { CircleCheckIcon } from 'lucide-react';

import { useI18n } from '../../i18n';

export function LoginSuccess({ session }: { session: BrainIdSession }) {
  const { t } = useI18n();
  const navigate = useNavigate();
  const name = session.user.displayName || session.user.username || session.user.email || '';

  return (
    <div className="flex flex-col items-center gap-3 text-center">
      <span className="grid size-12 place-items-center rounded-full bg-emerald-500/10 text-emerald-600 dark:text-emerald-400">
        <CircleCheckIcon className="size-6" />
      </span>
      <div className="space-y-1">
        <h1 className="text-xl font-semibold">{t('login.successTitle')}</h1>
        <p className="text-sm text-muted-foreground">
          {name ? `${name} · ` : ''}
          {t('login.successSubtitle')}
        </p>
      </div>
      <Button
        type="button"
        variant="outline"
        className="mt-2 w-full"
        onClick={() => navigate({ to: '/logout' })}
      >
        {t('login.logout')}
      </Button>
    </div>
  );
}
