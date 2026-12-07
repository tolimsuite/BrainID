import { Link } from '@tanstack/react-router';

import {
  AppWindowIcon,
  ArrowRightIcon,
  BadgeCheckIcon,
  KeyRoundIcon,
  KeySquareIcon,
  Link2Icon,
  LockKeyholeIcon,
  MonitorSmartphoneIcon,
  ShieldCheckIcon,
  ShieldIcon
} from 'lucide-react';

import { Card, CardContent, CardDescription, CardHeader } from '@brainid/share-ui';

import { useI18n } from '../../../i18n';

const actions = [
  { to: '/password', key: 'nav.password', icon: LockKeyholeIcon },
  { to: '/mfa', key: 'nav.mfa', icon: ShieldCheckIcon },
  { to: '/passkey', key: 'nav.passkey', icon: KeyRoundIcon },
  { to: '/socials', key: 'nav.socials', icon: Link2Icon },
  { to: '/tokens', key: 'nav.tokens', icon: KeySquareIcon },
  { to: '/app-password', key: 'nav.appPassword', icon: AppWindowIcon },
  { to: '/devices', key: 'nav.devices', icon: MonitorSmartphoneIcon },
  { to: '/identity', key: 'nav.identity', icon: BadgeCheckIcon },
  { to: '/privacy', key: 'nav.privacy', icon: ShieldIcon }
] as const;

export function QuickActions() {
  const { t } = useI18n();

  return (
    <Card>
      <CardHeader>
        <h2 className="font-heading text-lg font-semibold">{t('overview.quickActions')}</h2>
        <CardDescription>{t('overview.quickActionsDescription')}</CardDescription>
      </CardHeader>
      <CardContent>
        <ul className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
          {actions.map((action) => (
            <li key={action.to}>
              <Link
                to={action.to}
                className="flex items-center gap-2 rounded-lg border border-border px-3 py-2 text-sm transition-colors hover:bg-muted hover:text-foreground focus-visible:ring-2 focus-visible:ring-ring focus-visible:outline-none"
              >
                <action.icon className="size-4 shrink-0 text-muted-foreground" aria-hidden />
                <span className="truncate">{t(action.key)}</span>
                <ArrowRightIcon
                  className="ml-auto size-3.5 shrink-0 text-muted-foreground"
                  aria-hidden
                />
              </Link>
            </li>
          ))}
        </ul>
      </CardContent>
    </Card>
  );
}
