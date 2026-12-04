import type { LucideIcon } from 'lucide-react';
import {
  AppWindowIcon,
  Building2Icon,
  ClockIcon,
  DatabaseIcon,
  FolderOpenIcon,
  HistoryIcon,
  KeyRoundIcon,
  LayoutDashboardIcon,
  MonitorSmartphoneIcon,
  RefreshCwIcon,
  ScrollTextIcon,
  SettingsIcon,
  ShieldCheckIcon,
  UsersIcon,
  UsersRoundIcon
} from 'lucide-react';

export type NavPath =
  | '/dashboard'
  | '/identity'
  | '/organizations'
  | '/groups'
  | '/applications'
  | '/permissions'
  | '/roles'
  | '/data-policies'
  | '/access'
  | '/sessions'
  | '/history'
  | '/synchronization'
  | '/files'
  | '/jobs'
  | '/settings';

export type NavItem = {
  to: NavPath;
  labelKey: string;
  icon: LucideIcon;
};

export type NavSection = {
  labelKey: string;
  items: readonly NavItem[];
};

export const NAV_SECTIONS: readonly NavSection[] = [
  {
    labelKey: 'nav.sections.overview',
    items: [{ to: '/dashboard', labelKey: 'nav.dashboard', icon: LayoutDashboardIcon }]
  },
  {
    labelKey: 'nav.sections.identity',
    items: [
      { to: '/identity', labelKey: 'nav.identity', icon: UsersIcon },
      { to: '/organizations', labelKey: 'nav.organizations', icon: Building2Icon },
      { to: '/groups', labelKey: 'nav.groups', icon: UsersRoundIcon }
    ]
  },
  {
    labelKey: 'nav.sections.access',
    items: [
      { to: '/applications', labelKey: 'nav.applications', icon: AppWindowIcon },
      { to: '/permissions', labelKey: 'nav.permissions', icon: KeyRoundIcon },
      { to: '/roles', labelKey: 'nav.roles', icon: ShieldCheckIcon },
      { to: '/data-policies', labelKey: 'nav.dataPolicies', icon: DatabaseIcon }
    ]
  },
  {
    labelKey: 'nav.sections.operations',
    items: [
      { to: '/access', labelKey: 'nav.access', icon: ScrollTextIcon },
      { to: '/sessions', labelKey: 'nav.sessions', icon: MonitorSmartphoneIcon },
      { to: '/history', labelKey: 'nav.history', icon: HistoryIcon },
      { to: '/synchronization', labelKey: 'nav.synchronization', icon: RefreshCwIcon },
      { to: '/files', labelKey: 'nav.files', icon: FolderOpenIcon },
      { to: '/jobs', labelKey: 'nav.jobs', icon: ClockIcon }
    ]
  },
  {
    labelKey: 'nav.sections.system',
    items: [{ to: '/settings', labelKey: 'nav.settings', icon: SettingsIcon }]
  }
];

export function findNavItem(pathname: string): NavItem | undefined {
  return NAV_SECTIONS.flatMap((section) => section.items).find(
    (item) => pathname === item.to || pathname.startsWith(`${item.to}/`)
  );
}
