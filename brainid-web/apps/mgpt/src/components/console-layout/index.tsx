import { useState } from 'react';

import { Link, Navigate, Outlet, useNavigate, useRouterState } from '@tanstack/react-router';

import { LogOutIcon, MenuIcon, XIcon } from 'lucide-react';

import { Button, cn, toast } from '@brainid/share-ui';

import { useSession } from '../../context/session';
import { i18n, useI18n } from '../../i18n';
import { findNavItem, NAV_SECTIONS } from '../../navigation';
import { authClient } from '../../utils/client';
import { Brand } from '../brand';
import { LocaleButton } from '../locale-button';

export function ConsoleLayout() {
  const { t } = useI18n();
  const { session, clear } = useSession();
  const navigate = useNavigate();
  const pathname = useRouterState({ select: (state) => state.location.pathname });
  const [navOpen, setNavOpen] = useState(false);
  const activeItem = findNavItem(pathname);

  if (!session) {
    return <Navigate to="/login" replace />;
  }

  const displayName = session.user.displayName || session.user.username || session.user.email || '';
  const initials = displayName.slice(0, 1).toUpperCase() || 'B';

  async function handleLogout() {
    try {
      await authClient.logout();
    } catch {
      toast.error(i18n.t('logout.failed'), { id: 'logout-error', duration: 8000 });
    } finally {
      clear();
      void navigate({ to: '/login', replace: true });
    }
  }

  return (
    <div className="flex min-h-svh bg-muted/30">
      {navOpen ? (
        <button
          type="button"
          aria-label={t('common.closeNavigation')}
          className="fixed inset-0 z-30 bg-black/40 md:hidden"
          onClick={() => setNavOpen(false)}
        />
      ) : null}

      <aside
        className={cn(
          'fixed inset-y-0 left-0 z-40 flex w-64 flex-col border-r bg-sidebar text-sidebar-foreground md:static md:z-auto md:translate-x-0',
          navOpen ? 'translate-x-0' : '-translate-x-full'
        )}
      >
        <div className="flex h-16 items-center justify-between border-b px-4">
          <Brand />
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            className="md:hidden"
            aria-label={t('common.closeNavigation')}
            onClick={() => setNavOpen(false)}
          >
            <XIcon className="size-4" />
          </Button>
        </div>

        <nav className="flex-1 space-y-5 overflow-y-auto px-3 py-4">
          {NAV_SECTIONS.map((section) => (
            <div key={section.labelKey} className="space-y-1">
              <p className="px-2 text-[0.7rem] font-semibold uppercase tracking-wider text-muted-foreground">
                {t(section.labelKey)}
              </p>
              {section.items.map((item) => {
                const Icon = item.icon;
                return (
                  <Link
                    key={item.to}
                    to={item.to}
                    onClick={() => setNavOpen(false)}
                    className="flex items-center gap-2.5 rounded-lg px-2.5 py-2 text-sm text-muted-foreground hover:bg-sidebar-accent hover:text-sidebar-accent-foreground"
                    activeProps={{
                      className: 'bg-sidebar-accent font-medium text-sidebar-accent-foreground'
                    }}
                  >
                    <Icon className="size-4 shrink-0" />
                    <span className="truncate">{t(item.labelKey)}</span>
                  </Link>
                );
              })}
            </div>
          ))}
        </nav>

        <div className="border-t p-3">
          <div className="flex items-center gap-2.5 rounded-lg px-2 py-1.5">
            <span className="grid size-8 shrink-0 place-items-center rounded-full bg-brand-soft text-xs font-semibold text-brand">
              {initials}
            </span>
            <div className="min-w-0 flex-1">
              <p className="truncate text-sm font-medium">{displayName}</p>
              <p className="truncate text-xs text-muted-foreground">
                {session.user.instName || t('header.signedInAs')}
              </p>
            </div>
          </div>
        </div>
      </aside>

      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-20 flex h-14 items-center gap-3 border-b bg-background/90 px-4 backdrop-blur md:px-6">
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            className="md:hidden"
            aria-label={t('common.openNavigation')}
            onClick={() => setNavOpen(true)}
          >
            <MenuIcon className="size-4" />
          </Button>

          <div className="min-w-0">
            <p className="truncate text-sm font-semibold">
              {activeItem ? t(activeItem.labelKey) : t('nav.dashboard')}
            </p>
            <p className="hidden truncate text-xs text-muted-foreground sm:block">
              {t('app.subtitle')}
            </p>
          </div>

          <div className="ml-auto flex items-center gap-1.5">
            <LocaleButton />
            <span className="hidden max-w-40 truncate text-sm text-muted-foreground sm:block">
              {displayName}
            </span>
            <Button
              type="button"
              variant="ghost"
              size="icon-sm"
              aria-label={t('header.logout')}
              title={t('header.logout')}
              onClick={() => void handleLogout()}
            >
              <LogOutIcon className="size-4" />
            </Button>
          </div>
        </header>

        <main className="flex-1 px-4 py-6 md:px-8">
          <div className="mx-auto w-full max-w-6xl">
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  );
}
