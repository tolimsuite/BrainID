import { useState, type ComponentType } from 'react';

import { Link } from '@tanstack/react-router';

import {
  ArrowRightIcon,
  ArrowUpRightIcon,
  ChevronsUpDownIcon,
  FingerprintIcon,
  KeyRoundIcon,
  LayoutDashboardIcon,
  Loader2Icon,
  LogInIcon,
  LogOutIcon,
  ShieldCheckIcon
} from 'lucide-react';

import {
  Avatar,
  AvatarFallback,
  Button,
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuGroup,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
  toast
} from '@brainid/share-ui';

import { Brand } from '../../components/brand';
import { LocaleButton } from '../../components/locale-button';
import { useSession } from '../../context/session';
import { useGsapReveal } from '../../hooks/use-gsap-reveal';
import { i18n, useI18n } from '../../i18n';
import { managementConsoleUrl } from '../../utils/apps';
import { authClient } from '../../utils/client';
import { describeError } from '../../utils/errors';
import { buildSsoLogoutUrl } from '../../utils/sso';

type PortalApp = {
  id: string;
  nameKey: string;
  descriptionKey: string;
  icon: ComponentType<{ className?: string }>;
};

type PortalFeature = {
  id: string;
  titleKey: string;
  descriptionKey: string;
  icon: ComponentType<{ className?: string }>;
};

export function HomePage() {
  const { t } = useI18n();
  const { session, clear } = useSession();
  const [openingConsole, setOpeningConsole] = useState(false);
  const scope = useGsapReveal<HTMLDivElement>({ opacity: 0, y: 12 });

  const displayName = session
    ? session.user.displayName || session.user.username || session.user.email || ''
    : '';
  const initials = displayName.slice(0, 1).toUpperCase() || 'B';
  const institutionName = session?.user.instName || t('header.signedInAs');
  const isAdministrator = session?.authorities.includes('ROLE_ADMINISTRATORS') === true;
  const consoleUrl = isAdministrator ? managementConsoleUrl() : null;

  const apps: PortalApp[] =
    isAdministrator && consoleUrl
      ? [
          {
            id: 'mgpt',
            nameKey: 'home.apps.mgpt.name',
            descriptionKey: 'home.apps.mgpt.description',
            icon: LayoutDashboardIcon
          }
        ]
      : [];

  const features: PortalFeature[] = [
    {
      id: 'identity',
      titleKey: 'home.features.identity.title',
      descriptionKey: 'home.features.identity.description',
      icon: ShieldCheckIcon
    },
    {
      id: 'sso',
      titleKey: 'home.features.sso.title',
      descriptionKey: 'home.features.sso.description',
      icon: KeyRoundIcon
    },
    {
      id: 'security',
      titleKey: 'home.features.security.title',
      descriptionKey: 'home.features.security.description',
      icon: FingerprintIcon
    }
  ];

  async function handleOpenConsole() {
    if (!consoleUrl || openingConsole) {
      return;
    }
    setOpeningConsole(true);
    try {
      const congress = await authClient.createCongress('MANAGEMENT');
      const target = new URL('/login/callback', consoleUrl);
      target.searchParams.set('congress', congress);
      window.location.assign(target.toString());
    } catch (error) {
      setOpeningConsole(false);
      toast.error(describeError(error, i18n.t('console.openFailed')), {
        id: 'console-open',
        duration: 8000
      });
    }
  }

  async function handleLogout() {
    try {
      await authClient.logout();
    } catch {
      toast.error(i18n.t('logout.failed'), { id: 'logout-error', duration: 8000 });
    } finally {
      clear();
      window.location.assign(buildSsoLogoutUrl() ?? '/');
    }
  }

  return (
    <div className="flex min-h-svh flex-col bg-muted/40">
      <header className="sticky top-0 z-10 border-b bg-background/80 backdrop-blur">
        <div className="mx-auto flex w-full max-w-6xl items-center justify-between gap-4 px-6 py-4">
          <Brand />
          <div className="flex items-center gap-2">
            <LocaleButton />
            {session ? (
              <DropdownMenu>
                <DropdownMenuTrigger
                  render={
                    <Button
                      type="button"
                      variant="ghost"
                      size="sm"
                      className="gap-2 px-2"
                      aria-label={displayName}
                    />
                  }
                >
                  <Avatar className="size-6">
                    <AvatarFallback className="text-xs">{initials}</AvatarFallback>
                  </Avatar>
                  <span className="hidden max-w-40 truncate sm:inline">{displayName}</span>
                  <ChevronsUpDownIcon className="size-3.5 text-muted-foreground" />
                </DropdownMenuTrigger>
                <DropdownMenuContent align="end" className="min-w-56">
                  <DropdownMenuGroup>
                    <DropdownMenuLabel className="font-normal">
                      <div className="flex flex-col gap-1 px-1 py-1.5">
                        <span className="text-sm font-medium">{displayName}</span>
                        <span className="text-xs text-muted-foreground">{institutionName}</span>
                      </div>
                    </DropdownMenuLabel>
                  </DropdownMenuGroup>
                  <DropdownMenuSeparator />
                  {consoleUrl ? (
                    <DropdownMenuItem
                      disabled={openingConsole}
                      onClick={() => void handleOpenConsole()}
                    >
                      {openingConsole ? (
                        <Loader2Icon className="animate-spin" />
                      ) : (
                        <LayoutDashboardIcon />
                      )}
                      {t('header.console')}
                    </DropdownMenuItem>
                  ) : null}
                  <DropdownMenuItem onClick={() => void handleLogout()}>
                    <LogOutIcon />
                    {t('header.logout')}
                  </DropdownMenuItem>
                </DropdownMenuContent>
              </DropdownMenu>
            ) : (
              <Button
                type="button"
                className="bg-brand text-brand-foreground hover:bg-brand/90"
                render={<Link to="/login" />}
              >
                <LogInIcon />
                {t('header.signIn')}
              </Button>
            )}
          </div>
        </div>
      </header>

      <main className="mx-auto flex w-full max-w-6xl flex-1 flex-col gap-14 px-6 py-12">
        <div ref={scope} className="space-y-6">
          <div className="space-y-3">
            {session ? (
              <p className="inline-flex items-center gap-1.5 rounded-full bg-brand-soft px-3 py-1 text-xs font-medium text-brand">
                <span className="size-1.5 rounded-full bg-brand" />
                {institutionName}
              </p>
            ) : null}
            <h1 className="max-w-2xl font-heading text-3xl font-semibold tracking-tight sm:text-4xl">
              {session ? t('home.welcome', { name: displayName }) : t('home.heroTitle')}
            </h1>
            <p className="max-w-xl text-sm text-muted-foreground">
              {session ? t('home.signedInSubtitle') : t('home.heroSubtitle')}
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            {session ? (
              consoleUrl ? (
                <>
                  <Button
                    type="button"
                    className="bg-brand px-6 text-brand-foreground hover:bg-brand/90"
                    disabled={openingConsole}
                    onClick={() => void handleOpenConsole()}
                  >
                    {t('home.openConsole')}
                    {openingConsole ? <Loader2Icon className="animate-spin" /> : <ArrowRightIcon />}
                  </Button>
                  <Button
                    type="button"
                    variant="outline"
                    disabled={openingConsole}
                    onClick={() => void handleOpenConsole()}
                  >
                    {t('home.consoleLink')}
                    <ArrowUpRightIcon />
                  </Button>
                </>
              ) : null
            ) : (
              <Button
                className="bg-brand px-6 text-brand-foreground hover:bg-brand/90"
                render={<Link to="/login" />}
              >
                <LogInIcon />
                {t('home.signIn')}
              </Button>
            )}
          </div>
        </div>

        <section className="space-y-4">
          <h2 className="text-lg font-semibold">{t('home.featuresTitle')}</h2>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {features.map((feature) => {
              const Icon = feature.icon;
              return (
                <Card key={feature.id} className="h-full">
                  <CardHeader>
                    <span className="mb-2 grid size-10 place-items-center rounded-xl bg-brand-soft text-brand">
                      <Icon className="size-5" />
                    </span>
                    <CardTitle>{t(feature.titleKey)}</CardTitle>
                    <CardDescription>{t(feature.descriptionKey)}</CardDescription>
                  </CardHeader>
                </Card>
              );
            })}
          </div>
        </section>

        {session ? (
          <section className="space-y-4">
            <div className="flex flex-wrap items-baseline justify-between gap-2">
              <h2 className="text-lg font-semibold">{t('home.appsTitle')}</h2>
              <p className="text-sm text-muted-foreground">{t('home.appsHint')}</p>
            </div>
            {apps.length > 0 ? (
              <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
                {apps.map((app) => {
                  const Icon = app.icon;
                  return (
                    <button
                      key={app.id}
                      type="button"
                      disabled={openingConsole}
                      onClick={() => void handleOpenConsole()}
                      className="group block w-full rounded-xl text-left outline-none focus-visible:ring-3 focus-visible:ring-ring/50"
                    >
                      <Card className="h-full gap-4 transition-colors group-hover:ring-brand/40">
                        <CardHeader>
                          <span className="mb-2 grid size-10 place-items-center rounded-xl bg-brand-soft text-brand">
                            {openingConsole ? (
                              <Loader2Icon className="size-5 animate-spin" />
                            ) : (
                              <Icon className="size-5" />
                            )}
                          </span>
                          <CardTitle>{t(app.nameKey)}</CardTitle>
                          <CardDescription>{t(app.descriptionKey)}</CardDescription>
                        </CardHeader>
                        <CardContent className="mt-auto flex items-center justify-end gap-1 text-sm font-medium text-brand">
                          {t('home.openApp')}
                          <ArrowUpRightIcon className="size-4 transition-transform group-hover:-translate-y-0.5 group-hover:translate-x-0.5" />
                        </CardContent>
                      </Card>
                    </button>
                  );
                })}
              </div>
            ) : (
              <div className="rounded-xl border border-dashed px-6 py-10 text-center">
                <p className="text-sm font-medium">{t('home.noApps')}</p>
                <p className="mt-1 text-sm text-muted-foreground">{t('home.noAppsHint')}</p>
              </div>
            )}
          </section>
        ) : null}
      </main>

      <footer className="border-t py-6 text-center text-xs text-muted-foreground">
        {t('app.name')} · {t('app.subtitle')}
      </footer>
    </div>
  );
}
