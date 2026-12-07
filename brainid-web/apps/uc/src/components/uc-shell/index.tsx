import { useEffect, useState, type ReactNode } from 'react';

import { Link, useNavigate, useRouterState } from '@tanstack/react-router';

import { Loader2Icon, LogOutIcon, MenuIcon } from 'lucide-react';

import { Button, Sheet, SheetContent, SheetHeader, SheetTitle } from '@brainid/share-ui';

import { useSession } from '../../store/session';
import { useI18n } from '../../i18n';
import { authClient } from '../../utils/client';
import { buildOAuthLogoutUrl } from '../../utils/oauth';
import { Brand } from '../brand';
import { ThemeButton } from '../theme-button';
import { LocaleButton } from '../locale-button';

const navItems = [
  { to: '/', key: 'nav.overview' },
  { to: '/profile', key: 'nav.profile' },
  { to: '/password', key: 'nav.password' },
  { to: '/mfa', key: 'nav.mfa' },
  { to: '/passkey', key: 'nav.passkey' },
  { to: '/socials', key: 'nav.socials' },
  { to: '/tokens', key: 'nav.tokens' },
  { to: '/app-password', key: 'nav.appPassword' },
  { to: '/devices', key: 'nav.devices' },
  { to: '/identity', key: 'nav.identity' },
  { to: '/privacy', key: 'nav.privacy' }
] as const;

export function UcShell({ children }: { children: ReactNode }) {
  const { t } = useI18n();
  const { session } = useSession();
  const navigate = useNavigate();
  const pathname = useRouterState({ select: (state) => state.location.pathname });
  const [menuOpen, setMenuOpen] = useState(false);

  useEffect(() => {
    if (!session) {
      void navigate({ to: '/login', replace: true });
    }
  }, [navigate, session]);

  useEffect(() => {
    const active = navItems.find((item) => pathname === item.to);
    document.title = `${active ? t(active.key) : t('app.name')} · ${t('app.name')}`;
  }, [pathname, t]);

  if (!session) {
    return (
      <div className="grid min-h-svh place-items-center bg-background">
        <Loader2Icon
          className="size-6 animate-spin text-muted-foreground"
          aria-label={t('common.loading')}
        />
      </div>
    );
  }

  function signOut() {
    authClient.clear();
    const target = buildOAuthLogoutUrl();
    window.location.assign(target ?? '/login');
  }

  return (
    <div className="flex min-h-svh flex-col bg-muted/40">
      <header className="border-b border-border bg-background">
        <div className="mx-auto flex h-16 w-full max-w-5xl items-center justify-between gap-3 px-4 sm:px-5">
          <Brand />
          <nav
            aria-label={t('nav.label')}
            className="hidden min-w-0 flex-1 items-center gap-1 overflow-x-auto py-1 md:flex"
          >
            {navItems.map((item) => (
              <Link
                key={item.to}
                to={item.to}
                activeOptions={{ exact: item.to === '/' }}
                className="shrink-0 whitespace-nowrap rounded-md px-3 py-1.5 text-sm text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
                activeProps={{ className: 'bg-muted text-foreground font-medium' }}
              >
                {t(item.key)}
              </Link>
            ))}
          </nav>
          <div className="flex shrink-0 items-center gap-1.5">
            <LocaleButton />
            <ThemeButton />
            <Button
              type="button"
              variant="ghost"
              size="icon-sm"
              className="md:hidden"
              aria-label={t('common.openNavigation')}
              onClick={() => setMenuOpen(true)}
            >
              <MenuIcon className="size-4" aria-hidden />
            </Button>
            <Button
              type="button"
              variant="ghost"
              size="sm"
              aria-label={t('header.logout')}
              onClick={signOut}
            >
              <LogOutIcon className="size-4" aria-hidden />
              <span className="hidden sm:inline">{t('header.logout')}</span>
            </Button>
          </div>
        </div>
      </header>

      <Sheet open={menuOpen} onOpenChange={setMenuOpen}>
        <SheetContent side="left" closeLabel={t('common.closeNavigation')}>
          <SheetHeader>
            <SheetTitle>{t('nav.label')}</SheetTitle>
          </SheetHeader>
          <nav aria-label={t('nav.label')} className="flex flex-col gap-1 px-4 pb-6">
            {navItems.map((item) => (
              <Link
                key={item.to}
                to={item.to}
                activeOptions={{ exact: item.to === '/' }}
                onClick={() => setMenuOpen(false)}
                className="rounded-md px-3 py-2.5 text-sm text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
                activeProps={{ className: 'bg-muted text-foreground font-medium' }}
              >
                {t(item.key)}
              </Link>
            ))}
          </nav>
        </SheetContent>
      </Sheet>

      <main className="mx-auto w-full max-w-3xl flex-1 px-4 py-8 sm:px-5">{children}</main>
    </div>
  );
}
