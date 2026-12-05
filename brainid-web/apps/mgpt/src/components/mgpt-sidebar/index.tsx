import { useEffect, useState } from 'react';

import { Link } from '@tanstack/react-router';

import {
  AppWindowIcon,
  ChevronRightIcon,
  ChevronsUpDownIcon,
  Loader2Icon,
  LogOutIcon,
  XIcon
} from 'lucide-react';

import {
  Avatar,
  AvatarFallback,
  Button,
  Collapsible,
  CollapsibleContent,
  CollapsibleTrigger,
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuGroup,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
  Sidebar,
  SidebarContent,
  SidebarFooter,
  SidebarGroup,
  SidebarGroupLabel,
  SidebarHeader,
  SidebarMenu,
  SidebarMenuButton,
  SidebarMenuItem,
  SidebarMenuSub,
  SidebarMenuSubButton,
  SidebarMenuSubItem,
  useSidebar
} from '@brainid/share-ui';

import { useI18n } from '../../i18n';
import { NAV_SECTIONS, type NavGroup } from '../../navigation';
import { Brand } from '../brand';

type MgptSidebarProps = {
  pathname: string;
  displayName: string;
  initials: string;
  institutionName: string;
  openingUserCenter: boolean;
  onOpenUserCenter: () => void;
  onLogout: () => void;
};

function NavGroupItem({
  item,
  pathname,
  onNavigate
}: {
  item: NavGroup;
  pathname: string;
  onNavigate: () => void;
}) {
  const { t } = useI18n();
  const isActive = item.items.some(
    (child) => pathname === child.to || pathname.startsWith(`${child.to}/`)
  );
  const [open, setOpen] = useState(isActive);

  useEffect(() => {
    if (isActive) {
      setOpen(true);
    }
  }, [isActive]);

  const GroupIcon = item.icon;

  return (
    <SidebarMenuItem>
      <Collapsible open={open} onOpenChange={setOpen}>
        <CollapsibleTrigger
          render={<SidebarMenuButton className="group/trigger" tooltip={t(item.labelKey)} />}
        >
          <GroupIcon />
          <span>{t(item.labelKey)}</span>
          <ChevronRightIcon className="ml-auto transition-transform group-data-[state=open]/trigger:rotate-90" />
        </CollapsibleTrigger>
        <CollapsibleContent>
          <SidebarMenuSub className="ml-0 border-l-0 px-1.5">
            {item.items.map((child) => {
              const ChildIcon = child.icon;
              const childActive =
                pathname === child.to || pathname.startsWith(`${child.to}/`);
              return (
                <SidebarMenuSubItem key={child.to}>
                  <SidebarMenuSubButton
                    render={<Link to={child.to} aria-current={childActive ? 'page' : undefined} />}
                    isActive={childActive}
                    onClick={onNavigate}
                  >
                    <ChildIcon />
                    <span>{t(child.labelKey)}</span>
                  </SidebarMenuSubButton>
                </SidebarMenuSubItem>
              );
            })}
          </SidebarMenuSub>
        </CollapsibleContent>
      </Collapsible>
    </SidebarMenuItem>
  );
}

export function MgptSidebar({
  pathname,
  displayName,
  initials,
  institutionName,
  openingUserCenter,
  onOpenUserCenter,
  onLogout
}: MgptSidebarProps) {
  const { t } = useI18n();
  const { isMobile, setOpenMobile } = useSidebar();

  return (
    <Sidebar variant="inset">
      <SidebarHeader>
        <div className="flex items-center gap-2">
          <SidebarMenu className="flex-1">
            <SidebarMenuItem>
              <SidebarMenuButton
                size="lg"
                render={<Link to="/dashboard" />}
                onClick={() => setOpenMobile(false)}
              >
                <Brand />
              </SidebarMenuButton>
            </SidebarMenuItem>
          </SidebarMenu>
          {isMobile ? (
            <Button
              type="button"
              variant="ghost"
              size="icon-sm"
              aria-label={t('common.closeNavigation')}
              title={t('common.closeNavigation')}
              onClick={() => setOpenMobile(false)}
            >
              <XIcon className="size-4" />
            </Button>
          ) : null}
        </div>
      </SidebarHeader>

      <SidebarContent>
        {NAV_SECTIONS.map((section) => (
          <SidebarGroup key={section.labelKey}>
            <SidebarGroupLabel>{t(section.labelKey)}</SidebarGroupLabel>
            <SidebarMenu>
              {section.items.map((item) => {
                if ('to' in item) {
                  const Icon = item.icon;
                  const isActive = pathname === item.to || pathname.startsWith(`${item.to}/`);
                  return (
                    <SidebarMenuItem key={item.to}>
                      <SidebarMenuButton
                        render={
                          <Link
                            to={item.to}
                            aria-current={isActive ? 'page' : undefined}
                          />
                        }
                        isActive={isActive}
                        tooltip={t(item.labelKey)}
                        onClick={() => setOpenMobile(false)}
                      >
                        <Icon />
                        <span>{t(item.labelKey)}</span>
                      </SidebarMenuButton>
                    </SidebarMenuItem>
                  );
                }

                return (
                  <NavGroupItem
                    key={item.labelKey}
                    item={item}
                    pathname={pathname}
                    onNavigate={() => setOpenMobile(false)}
                  />
                );
              })}
            </SidebarMenu>
          </SidebarGroup>
        ))}
      </SidebarContent>

      <SidebarFooter>
        <SidebarMenu>
          <SidebarMenuItem>
            <DropdownMenu>
              <DropdownMenuTrigger
                render={
                  <SidebarMenuButton
                    size="lg"
                    className="data-[state=open]:bg-sidebar-accent data-[state=open]:text-sidebar-accent-foreground"
                  />
                }
              >
                <Avatar className="size-8 rounded-lg">
                  <AvatarFallback className="rounded-lg">{initials}</AvatarFallback>
                </Avatar>
                <div className="grid flex-1 text-left text-sm leading-tight">
                  <span className="truncate font-medium">{displayName}</span>
                  <span className="truncate text-xs">{institutionName}</span>
                </div>
                <ChevronsUpDownIcon className="ml-auto size-4" />
              </DropdownMenuTrigger>
              <DropdownMenuContent side="right" align="end" className="min-w-56">
                <DropdownMenuGroup>
                  <DropdownMenuLabel className="font-normal">
                    <div className="flex flex-col gap-1 px-1 py-1.5">
                      <span className="text-sm font-medium">{displayName}</span>
                      <span className="text-xs text-muted-foreground">{institutionName}</span>
                    </div>
                  </DropdownMenuLabel>
                </DropdownMenuGroup>
                <DropdownMenuSeparator />
                <DropdownMenuItem disabled={openingUserCenter} onClick={onOpenUserCenter}>
                  {openingUserCenter ? <Loader2Icon className="animate-spin" /> : <AppWindowIcon />}
                  <span>{t('header.userCenter')}</span>
                </DropdownMenuItem>
                <DropdownMenuItem variant="destructive" onClick={onLogout}>
                  <LogOutIcon />
                  <span>{t('header.logout')}</span>
                </DropdownMenuItem>
              </DropdownMenuContent>
            </DropdownMenu>
          </SidebarMenuItem>
        </SidebarMenu>
      </SidebarFooter>
    </Sidebar>
  );
}
