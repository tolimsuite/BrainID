import { useEffect, type ReactNode } from 'react';

import { Link, useNavigate } from '@tanstack/react-router';

import { Loader2Icon, LogOutIcon } from 'lucide-react';

import { Button } from '@brainid/share-ui';

import { useSession } from '../../context/session';
import { useI18n } from '../../i18n';
import { authClient } from '../../utils/client';
import { buildSsoLogoutUrl } from '../../utils/sso';
import { Brand } from '../brand';
import { ThemeButton } from '../theme-button';
import { LocaleButton } from '../locale-button';

const navItems = [
  { to: '/profile', key: 'nav.profile' },
  { to: '/password', key: 'nav.password' },
  { to: '/mfa', key: 'nav.mfa' },
  { to: '/passkey', key: 'nav.passkey' },
  { to: '/socials', key: 'nav.socials' }
] as const;

export function UcShell({ children }: { children: ReactNode }) {
  const { t } = useI18n();
  const { session } = useSession();
  const navigate = useNavigate();

  useEffect(() => {
    if (!session) {
      void navigate({ to: '/login', replace: true });
    }
  }, [navigate, session]);

  if (!session) {
    return (
      <div className="grid min-h-svh place-items-center bg-background">
        <Loader2Icon className="size-6 animate-spin text-muted-foreground" />
      </div>
    );
  }

  function signOut() {
    authClient.clear();
    const target = buildSsoLogoutUrl();
    window.location.assign(target ?? '/login');
  }

  return (
    <div className="flex min-h-svh flex-col bg-muted/40">
      <header className="border-b border-border bg-background">
        <div className="mx-auto flex h-16 w-full max-w-5xl items-center justify-between gap-4 px-5">
          <Brand />
          <nav aria-label={t('nav.label')} className="flex max-w-full items-center gap-1 overflow-x-auto">
            {navItems.map((item) => (
              <Link
                key={item.to}
                to={item.to}
                className="rounded-md px-3 py-1.5 text-sm text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
                activeProps={{ className: 'bg-muted text-foreground font-medium' }}
              >
                {t(item.key)}
              </Link>
            ))}
          </nav>
          <div className="flex items-center gap-2">
            <LocaleButton />
            <ThemeButton />
            <Button type="button" variant="ghost" size="sm" onClick={signOut}>
              <LogOutIcon className="size-4" />
              <span className="hidden sm:inline">{t('header.logout')}</span>
            </Button>
          </div>
        </div>
      </header>
      <main className="mx-auto w-full max-w-3xl flex-1 px-5 py-8">{children}</main>
    </div>
  );
}