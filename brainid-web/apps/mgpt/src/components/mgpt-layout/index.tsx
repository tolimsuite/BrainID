import { useEffect, useState, type CSSProperties } from 'react';

import { Link, Navigate, Outlet, useRouterState } from '@tanstack/react-router';

import {
  Breadcrumb,
  BreadcrumbItem,
  BreadcrumbLink,
  BreadcrumbList,
  BreadcrumbPage,
  BreadcrumbSeparator,
  SidebarInset,
  SidebarProvider,
  SidebarTrigger,
  toast
} from '@brainid/share-ui';

import { useSession } from '../../context/session';
import { i18n, useI18n } from '../../i18n';
import { findNavItem } from '../../navigation';
import { authClient } from '../../utils/client';
import { describeError } from '../../utils/errors';
import { buildUserCenterCallbackUrl } from '../../utils/uc';
import { MgptSidebar } from '../mgpt-sidebar';
import { LocaleButton } from '../locale-button';

export function MgptLayout() {
  const { t } = useI18n();
  const { session } = useSession();
  const [openingUserCenter, setOpeningUserCenter] = useState(false);
  const location = useRouterState({ select: (state) => state.location });
  const pathname = location.pathname;
  const activeItem = findNavItem(pathname, location.hash);
  const activeTitle = activeItem ? t(activeItem.labelKey) : t('nav.dashboard');

  useEffect(() => {
    document.title = `${activeTitle} · ${t('app.name')}`;
  }, [activeTitle, t]);

  if (!session) {
    return <Navigate to="/login" replace />;
  }

  const displayName = session.user.displayName || session.user.username || session.user.email || '';
  const initials = displayName.slice(0, 1).toUpperCase() || 'B';
  const institutionName = session.user.instName || t('header.signedInAs');

  async function handleOpenUserCenter() {
    if (openingUserCenter) {
      return;
    }
    setOpeningUserCenter(true);
    try {
      const congress = await authClient.createCongress('UC');
      window.location.assign(buildUserCenterCallbackUrl(congress));
    } catch (error) {
      setOpeningUserCenter(false);
      toast.error(describeError(error, i18n.t('header.userCenterOpenFailed')), {
        id: 'user-center-open',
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
      authClient.clear();
      window.location.assign('/login');
    }
  }

  return (
    <SidebarProvider style={{ '--sidebar-width': '15rem' } as CSSProperties}>
      <MgptSidebar
        pathname={pathname}
        displayName={displayName}
        initials={initials}
        institutionName={institutionName}
        openingUserCenter={openingUserCenter}
        onOpenUserCenter={() => void handleOpenUserCenter()}
        onLogout={() => void handleLogout()}
      />

      <SidebarInset>
        <header className="flex h-16 shrink-0 items-center gap-2 border-b px-4">
          <SidebarTrigger className="-ml-1" aria-label={t('common.openNavigation')} />
          <Breadcrumb>
            <BreadcrumbList>
              <BreadcrumbItem className="hidden md:block">
                <BreadcrumbLink render={<Link to="/home/dashboard" />}>
                  {t('app.name')}
                </BreadcrumbLink>
              </BreadcrumbItem>
              <BreadcrumbSeparator className="hidden md:block" />
              <BreadcrumbItem>
                <BreadcrumbPage>{activeTitle}</BreadcrumbPage>
              </BreadcrumbItem>
            </BreadcrumbList>
          </Breadcrumb>
          <div className="ml-auto flex items-center gap-1.5">
            <LocaleButton />
          </div>
        </header>

        <div className="flex flex-1 flex-col gap-4 p-4 md:p-6">
          <Outlet />
        </div>
      </SidebarInset>
    </SidebarProvider>
  );
}
