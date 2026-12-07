import { Link } from '@tanstack/react-router';

import { MailIcon, PhoneIcon, UserRoundIcon } from 'lucide-react';

import { Button, Card, CardContent } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';
import type { UcProfile } from '../../../utils/uc-api';
import { profileInitial } from '../model';

type WelcomeCardProps = {
  profile: UcProfile | null;
};

export function WelcomeCard({ profile }: WelcomeCardProps) {
  const { t } = useI18n();

  if (!profile) {
    return (
      <Card>
        <CardContent>
          <p role="status" className="text-sm text-muted-foreground">
            {t('overview.profileUnavailable')}
          </p>
        </CardContent>
      </Card>
    );
  }

  const name = profile.displayName || profile.nickName || profile.username || '—';

  return (
    <Card>
      <CardContent className="flex flex-col items-start gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div className="flex min-w-0 items-center gap-4">
          {profile.picture ? (
            <img
              src={profile.picture}
              alt={t('profile.avatar')}
              className="size-16 shrink-0 rounded-full border border-border object-cover"
            />
          ) : (
            <span
              aria-hidden
              className="grid size-16 shrink-0 place-items-center rounded-full bg-muted text-lg font-medium text-muted-foreground"
            >
              {profileInitial(profile)}
            </span>
          )}
          <div className="min-w-0 space-y-1">
            <p className="truncate font-heading text-lg font-semibold">{name}</p>
            {profile.username ? (
              <p className="truncate text-xs text-muted-foreground">@{profile.username}</p>
            ) : null}
            <div className="flex flex-wrap gap-x-4 gap-y-1 text-xs text-muted-foreground">
              <span className="inline-flex min-w-0 items-center gap-1.5">
                <MailIcon className="size-3.5 shrink-0" aria-hidden />
                <span className="truncate">
                  <span className="sr-only">{t('overview.email')}: </span>
                  {profile.email || t('overview.notSet')}
                </span>
              </span>
              <span className="inline-flex min-w-0 items-center gap-1.5">
                <PhoneIcon className="size-3.5 shrink-0" aria-hidden />
                <span className="truncate">
                  <span className="sr-only">{t('overview.mobile')}: </span>
                  {profile.mobile || t('overview.notSet')}
                </span>
              </span>
            </div>
          </div>
        </div>
        <Button
          type="button"
          variant="outline"
          size="sm"
          className="shrink-0"
          render={<Link to="/profile" />}
        >
          <UserRoundIcon className="size-4" aria-hidden />
          {t('overview.viewProfile')}
        </Button>
      </CardContent>
    </Card>
  );
}
