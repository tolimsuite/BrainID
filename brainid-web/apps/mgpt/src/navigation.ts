import type { LucideIcon } from 'lucide-react';
import {
  ActivityIcon,
  BlocksIcon,
  BoxesIcon,
  BracesIcon,
  Building2Icon,
  CableIcon,
  ClipboardCheckIcon,
  CogIcon,
  DatabaseZapIcon,
  FileBadgeIcon,
  FileClockIcon,
  FileTextIcon,
  FingerprintIcon,
  FolderOpenIcon,
  GaugeIcon,
  GitBranchIcon,
  HistoryIcon,
  HomeIcon,
  InfoIcon,
  KeyRoundIcon,
  LayoutGridIcon,
  LockKeyholeIcon,
  MailIcon,
  MessageSquareIcon,
  MonitorSmartphoneIcon,
  NetworkIcon,
  PlugIcon,
  RadarIcon,
  RefreshCwIcon,
  ScaleIcon,
  ScrollTextIcon,
  SendIcon,
  ServerIcon,
  SettingsIcon,
  Share2Icon,
  ShieldAlertIcon,
  ShieldCheckIcon,
  SlidersIcon,
  TagIcon,
  TimerIcon,
  UserCogIcon,
  UserPlusIcon,
  UserRoundCogIcon,
  UsersIcon,
  WorkflowIcon,
  ZapIcon
} from 'lucide-react';

export type NavPath =
  | '/home/dashboard'
  | '/home/quick-actions'
  | '/home/app-list'
  | '/home/about'
  | '/security/dashboard'
  | '/users/organizations'
  | '/users/list'
  | '/users/invitations'
  | '/users/lifecycle'
  | '/users/tags'
  | '/users/groups'
  | '/users/group-members'
  | '/authentication/applications'
  | '/authentication/application-settings'
  | '/access/roles'
  | '/access/permissions'
  | '/authentication/resources'
  | '/access/permission-templates'
  | '/access/authorization'
  | '/access/special-access'
  | '/tools/sessions'
  | '/tools/session-policies'
  | '/tools/radius'
  | '/authentication/keys'
  | '/security/risk'
  | '/access/reviews'
  | '/security/privacy'
  | '/configuration/system'
  | '/configuration/siem'
  | '/tools/migrations'
  | '/authentication/federation'
  | '/configuration/notifications'
  | '/tools/files'
  | '/configuration/synchronizers'
  | '/configuration/sync-advanced'
  | '/configuration/connectors'
  | '/access/social'
  | '/configuration/ldap'
  | '/configuration/email'
  | '/configuration/sms'
  | '/configuration/password-policy'
  | '/audit/logs/login'
  | '/audit/logs/access'
  | '/audit/logs/synchronizer'
  | '/audit/logs/connector'
  | '/audit/logs/system'
  | '/audit/events';

export type NavLeaf = {
  to: NavPath;
  hash?: string;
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

const HOME_GROUP: NavGroup = {
  labelKey: 'nav.sidebarGroups.home',
  icon: HomeIcon,
  items: [
    { to: '/home/dashboard', labelKey: 'nav.sidebarItems.homeDashboard', icon: GaugeIcon },
    { to: '/home/quick-actions', labelKey: 'nav.sidebarItems.quickActions', icon: ZapIcon },
    { to: '/home/app-list', labelKey: 'nav.sidebarItems.appList', icon: LayoutGridIcon },
    { to: '/home/about', labelKey: 'nav.sidebarItems.versionFeatures', icon: InfoIcon }
  ]
};

const USER_GROUP: NavGroup = {
  labelKey: 'nav.sidebarGroups.users',
  icon: UsersIcon,
  items: [
    { to: '/users/organizations', labelKey: 'nav.sidebarItems.organizations', icon: Building2Icon },
    { to: '/users/list', labelKey: 'nav.sidebarItems.users', icon: UsersIcon },
    { to: '/users/groups', labelKey: 'nav.sidebarItems.groups', icon: UserRoundCogIcon },
    { to: '/users/tags', labelKey: 'nav.sidebarItems.tags', icon: TagIcon },
    { to: '/users/lifecycle', labelKey: 'nav.sidebarItems.userLifecycle', icon: UserPlusIcon },
    {
      to: '/users/invitations',
      hash: 'invitations',
      labelKey: 'nav.sidebarItems.invitations',
      icon: MailIcon
    }
  ]
};

const AUTH_GROUP: NavGroup = {
  labelKey: 'nav.sidebarGroups.authentication',
  icon: FingerprintIcon,
  items: [
    {
      to: '/authentication/applications',
      labelKey: 'nav.sidebarItems.applications',
      icon: BlocksIcon
    },
    {
      to: '/authentication/federation',
      hash: 'oidc',
      labelKey: 'nav.sidebarItems.providers',
      icon: ServerIcon
    },
    {
      to: '/authentication/federation',
      hash: 'scim',
      labelKey: 'nav.sidebarItems.integrations',
      icon: PlugIcon
    },
    { to: '/authentication/resources', labelKey: 'nav.sidebarItems.resources', icon: BoxesIcon },
    {
      to: '/authentication/application-settings',
      hash: 'keys',
      labelKey: 'nav.sidebarItems.certificates',
      icon: FileBadgeIcon
    },
    { to: '/authentication/keys', labelKey: 'nav.sidebarItems.keys', icon: KeyRoundIcon }
  ]
};

const AUTHORIZATION_GROUP: NavGroup = {
  labelKey: 'nav.sidebarGroups.accessControl',
  icon: KeyRoundIcon,
  items: [
    { to: '/access/roles', labelKey: 'nav.sidebarItems.roles', icon: ShieldCheckIcon },
    { to: '/access/permissions', labelKey: 'nav.sidebarItems.permissions', icon: KeyRoundIcon },
    {
      to: '/access/reviews',
      hash: 'reviews',
      labelKey: 'nav.sidebarItems.accessReviews',
      icon: ClipboardCheckIcon
    },
    {
      to: '/access/authorization',
      hash: 'policies',
      labelKey: 'nav.sidebarItems.policies',
      icon: SlidersIcon
    },
    {
      to: '/access/authorization',
      hash: 'user-grants',
      labelKey: 'nav.sidebarItems.grants',
      icon: GitBranchIcon
    },
    {
      to: '/access/authorization',
      hash: 'models',
      labelKey: 'nav.sidebarItems.policyModels',
      icon: BracesIcon
    },
    {
      to: '/access/authorization',
      hash: 'adapters',
      labelKey: 'nav.sidebarItems.policyAdapters',
      icon: CogIcon
    },
    {
      to: '/authentication/application-settings',
      hash: 'actions',
      labelKey: 'nav.sidebarItems.executors',
      icon: WorkflowIcon
    },
    {
      to: '/authentication/federation',
      hash: 'saml',
      labelKey: 'nav.sidebarItems.federation',
      icon: Share2Icon
    },
    { to: '/access/social', labelKey: 'nav.sidebarItems.social', icon: Share2Icon },
    {
      to: '/users/invitations',
      hash: 'accounts',
      labelKey: 'nav.sidebarItems.specialAccounts',
      icon: UserCogIcon
    },
    {
      to: '/access/special-access',
      labelKey: 'nav.sidebarItems.specialAccess',
      icon: ScrollTextIcon
    }
  ]
};

const SECURITY_GROUP: NavGroup = {
  labelKey: 'nav.sidebarGroups.security',
  icon: ShieldAlertIcon,
  items: [
    {
      to: '/security/risk',
      hash: 'ip-rules',
      labelKey: 'nav.sidebarItems.riskControls',
      icon: ShieldAlertIcon
    },
    {
      to: '/access/reviews',
      hash: 'reviews',
      labelKey: 'nav.sidebarItems.accessGovernance',
      icon: ScaleIcon
    },
    { to: '/security/privacy', labelKey: 'nav.sidebarItems.privacyRequests', icon: FileTextIcon }
  ]
};

const TOOLS_GROUP: NavGroup = {
  labelKey: 'nav.sidebarGroups.tools',
  icon: CogIcon,
  items: [
    { to: '/tools/sessions', labelKey: 'nav.sidebarItems.sessions', icon: MonitorSmartphoneIcon },
    {
      to: '/tools/session-policies',
      labelKey: 'nav.sidebarItems.sessionPolicies',
      icon: TimerIcon
    },
    { to: '/tools/radius', labelKey: 'nav.sidebarItems.radius', icon: RadarIcon },
    { to: '/tools/migrations', labelKey: 'nav.sidebarItems.migrations', icon: DatabaseZapIcon },
    { to: '/tools/files', labelKey: 'nav.sidebarItems.files', icon: FolderOpenIcon }
  ]
};

const CONFIG_GROUP: NavGroup = {
  labelKey: 'nav.sidebarGroups.configuration',
  icon: SettingsIcon,
  items: [
    {
      to: '/configuration/system',
      labelKey: 'nav.sidebarItems.systemSettings',
      icon: SettingsIcon
    },
    { to: '/configuration/connectors', labelKey: 'nav.sidebarItems.connectors', icon: CableIcon },
    {
      to: '/configuration/synchronizers',
      labelKey: 'nav.sidebarItems.synchronizers',
      icon: RefreshCwIcon
    },
    {
      to: '/configuration/sync-advanced',
      labelKey: 'nav.sidebarItems.syncAdvanced',
      icon: DatabaseZapIcon
    },
    { to: '/configuration/ldap', labelKey: 'nav.sidebarItems.ldap', icon: NetworkIcon },
    { to: '/configuration/email', labelKey: 'nav.sidebarItems.email', icon: MailIcon },
    { to: '/configuration/sms', labelKey: 'nav.sidebarItems.sms', icon: MessageSquareIcon },
    {
      to: '/configuration/notifications',
      hash: 'templates',
      labelKey: 'nav.sidebarItems.notifications',
      icon: SendIcon
    },
    {
      to: '/configuration/password-policy',
      labelKey: 'nav.sidebarItems.passwordPolicy',
      icon: LockKeyholeIcon
    },
    { to: '/configuration/siem', labelKey: 'nav.sidebarItems.siem', icon: RadarIcon }
  ]
};

const AUDIT_GROUP: NavGroup = {
  labelKey: 'nav.sidebarGroups.audit',
  icon: HistoryIcon,
  items: [
    { to: '/audit/logs/login', labelKey: 'nav.sidebarItems.loginLogs', icon: FileClockIcon },
    { to: '/audit/logs/access', labelKey: 'nav.sidebarItems.accessLogs', icon: ScrollTextIcon },
    {
      to: '/audit/logs/synchronizer',
      labelKey: 'nav.sidebarItems.synchronizerLogs',
      icon: RefreshCwIcon
    },
    { to: '/audit/logs/connector', labelKey: 'nav.sidebarItems.connectorLogs', icon: CableIcon },
    { to: '/audit/logs/system', labelKey: 'nav.sidebarItems.systemLogs', icon: FileTextIcon },
    {
      to: '/audit/events',
      hash: 'events',
      labelKey: 'nav.sidebarItems.eventStream',
      icon: ActivityIcon
    }
  ]
};

export const NAV_SECTIONS: readonly NavSection[] = [
  {
    labelKey: '',
    items: [
      HOME_GROUP,
      USER_GROUP,
      AUTH_GROUP,
      AUTHORIZATION_GROUP,
      SECURITY_GROUP,
      TOOLS_GROUP,
      CONFIG_GROUP,
      AUDIT_GROUP
    ]
  }
];

export function findNavItem(pathname: string, hash?: string): NavLeaf | undefined {
  const normalizedHash = hash?.replace(/^#/, '');
  const matches = NAV_SECTIONS.flatMap((section) =>
    section.items.flatMap((item) => ('to' in item ? [item] : item.items))
  ).filter((item) => pathname === item.to || pathname.startsWith(`${item.to}/`));
  return (
    matches.find((item) => normalizedHash && item.hash === normalizedHash) ??
    matches.sort((left, right) => right.to.length - left.to.length)[0]
  );
}
