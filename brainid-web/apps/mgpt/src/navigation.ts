import type { LucideIcon } from 'lucide-react';
import {
  BlocksIcon,
  Building2Icon,
  CableIcon,
  DatabaseZapIcon,
  FileTextIcon,
  FileClockIcon,
  FingerprintIcon,
  GaugeIcon,
  HistoryIcon,
  KeyRoundIcon,
  MailIcon,
  MessageSquareIcon,
  MonitorSmartphoneIcon,
  NetworkIcon,
  RadarIcon,
  RefreshCwIcon,
  ScrollTextIcon,
  SettingsIcon,
  Share2Icon,
  ShieldCheckIcon,
  TagIcon,
  TimerIcon,
  UsersIcon,
  UsersRoundIcon,
  UserRoundCogIcon
} from 'lucide-react';

export type NavPath =
  | '/dashboard'
  | '/organizations'
  | '/identity'
  | '/tags'
  | '/groups'
  | '/group-members'
  | '/applications'
  | '/roles'
  | '/permissions'
  | '/access'
  | '/sessions'
  | '/session-policies'
  | '/settings'
  | '/settings/siem'
  | '/settings/migrations'
  | '/synchronization'
  | '/connectors'
  | '/settings/social'
  | '/settings/ldap'
  | '/settings/email'
  | '/settings/sms'
  | '/settings/password-policy'
  | '/logs/login'
  | '/logs/access'
  | '/logs/synchronizer'
  | '/logs/connector'
  | '/logs/system';

export type NavLeaf = {
  to: NavPath;
  labelKey: string;
  icon: LucideIcon;
};

export type NavGroup = {
  labelKey: string;
  icon: LucideIcon;
  items: readonly NavLeaf[];
};

export type NavItem = NavLeaf | NavGroup;

export type NavSection = {
  labelKey: string;
  items: readonly NavItem[];
};

export const NAV_SECTIONS: readonly NavSection[] = [
  {
    labelKey: 'nav.sections.overview',
    items: [{ to: '/dashboard', labelKey: 'nav.dashboard', icon: GaugeIcon }]
  },
  {
    labelKey: 'nav.sections.control',
    items: [
      {
        labelKey: 'nav.identityControl',
        icon: FingerprintIcon,
        items: [
          { to: '/organizations', labelKey: 'nav.organizations', icon: Building2Icon },
          { to: '/identity', labelKey: 'nav.users', icon: UsersIcon },
          { to: '/tags', labelKey: 'nav.tags', icon: TagIcon },
          { to: '/groups', labelKey: 'nav.groups', icon: UserRoundCogIcon },
          { to: '/group-members', labelKey: 'nav.groupMembers', icon: UsersRoundIcon }
        ]
      },
      { to: '/applications', labelKey: 'nav.applications', icon: BlocksIcon },
      {
        labelKey: 'nav.permissionControl',
        icon: KeyRoundIcon,
        items: [
          { to: '/roles', labelKey: 'nav.roles', icon: ShieldCheckIcon },
          { to: '/permissions', labelKey: 'nav.permissions', icon: KeyRoundIcon }
        ]
      },
      {
        labelKey: 'nav.accessControl',
        icon: ShieldCheckIcon,
        items: [
          { to: '/access', labelKey: 'nav.access', icon: ScrollTextIcon },
          { to: '/sessions', labelKey: 'nav.sessions', icon: MonitorSmartphoneIcon },
          { to: '/session-policies', labelKey: 'nav.sessionPolicies', icon: TimerIcon }
        ]
      }
    ]
  },
  {
    labelKey: 'nav.sections.other',
    items: [
      {
        labelKey: 'nav.configuration',
        icon: SettingsIcon,
        items: [
          { to: '/settings', labelKey: 'nav.institutions', icon: Building2Icon },
          { to: '/synchronization', labelKey: 'nav.synchronizers', icon: RefreshCwIcon },
          { to: '/connectors', labelKey: 'nav.connectors', icon: CableIcon },
          { to: '/settings/social', labelKey: 'nav.socialServices', icon: Share2Icon },
          { to: '/settings/ldap', labelKey: 'nav.ldap', icon: NetworkIcon },
          { to: '/settings/email', labelKey: 'nav.email', icon: MailIcon },
          { to: '/settings/sms', labelKey: 'nav.sms', icon: MessageSquareIcon },
          { to: '/settings/password-policy', labelKey: 'nav.passwordPolicy', icon: KeyRoundIcon },
          { to: '/settings/siem', labelKey: 'nav.siem', icon: RadarIcon },
          { to: '/settings/migrations', labelKey: 'nav.migrations', icon: DatabaseZapIcon }
        ]
      },
      {
        labelKey: 'nav.audit',
        icon: HistoryIcon,
        items: [
          { to: '/logs/login', labelKey: 'nav.loginLogs', icon: FileClockIcon },
          { to: '/logs/access', labelKey: 'nav.accessLogs', icon: ScrollTextIcon },
          { to: '/logs/synchronizer', labelKey: 'nav.synchronizerLogs', icon: RefreshCwIcon },
          { to: '/logs/connector', labelKey: 'nav.connectorLogs', icon: CableIcon },
          { to: '/logs/system', labelKey: 'nav.systemLogs', icon: FileTextIcon }
        ]
      }
    ]
  }
];

export function findNavItem(pathname: string): NavLeaf | undefined {
  return NAV_SECTIONS.flatMap((section) =>
    section.items.flatMap((item) => ('to' in item ? [item] : item.items))
  )
    .filter((item) => pathname === item.to || pathname.startsWith(`${item.to}/`))
    .sort((left, right) => right.to.length - left.to.length)[0];
}
