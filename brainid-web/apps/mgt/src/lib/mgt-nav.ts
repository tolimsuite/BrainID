import {
  Activity01Icon,
  AlertCircleIcon,
  ApiIcon,
  AppWindowIcon,
  Audit01Icon,
  Building01Icon,
  Certificate01Icon,
  ChatUserIcon,
  CodeIcon,
  DashboardSpeed01Icon,
  DashboardSquare01Icon,
  Database01Icon,
  Database02Icon,
  DeletePutBackIcon,
  Download01Icon,
  File02Icon,
  FileSearchIcon,
  FileSecurityIcon,
  FileValidationIcon,
  Globe02Icon,
  HierarchyIcon,
  InformationSquareIcon,
  Key01Icon,
  Link01Icon,
  Link02Icon,
  LockKeyIcon,
  LockPasswordIcon,
  Login01Icon,
  Mail01Icon,
  Mail02Icon,
  MailAccount01Icon,
  MessageDone01Icon,
  MonitorDotIcon,
  Plug01Icon,
  RefreshCwIcon,
  SecurityPasswordIcon,
  ServerStack01Icon,
  Settings02Icon,
  Shield01Icon,
  ShieldKeyIcon,
  SlidersHorizontalIcon,
  SlidersVerticalIcon,
  SmartPhone01Icon,
  Timer01Icon,
  Upload01Icon,
  UserGroupIcon,
  UserListIcon
} from "@hugeicons/core-free-icons";
import type { IconSvgElement } from "@hugeicons/react";

export interface MgtNavChild {
  labelKey: string;
  to: string;
}

export interface MgtNavItem {
  children?: MgtNavChild[];
  icon: IconSvgElement;
  labelKey: string;
  to?: string;
}

export interface MgtNavGroup {
  items: MgtNavItem[];
  labelKey: string;
}

export interface MgtNavMatch {
  groupLabelKey: string;
  labelKey: string;
}

function navItem(
  key: string,
  icon: IconSvgElement,
  to?: string,
  children?: MgtNavChild[]
): MgtNavItem {
  return { children, icon, labelKey: `console.nav.items.${key}`, to };
}

function navChild(key: string, to: string): MgtNavChild {
  return { labelKey: `console.nav.items.${key}`, to };
}

export const mgtNavGroups: MgtNavGroup[] = [
  {
    labelKey: "console.nav.groups.dashboards",
    items: [
      navItem("dataDashboards", DashboardSpeed01Icon, undefined, [
        navChild("dashboard", "/"),
        navChild("securityDashboard", "/dashboards/security")
      ]),
      navItem("monitorDashboards", MonitorDotIcon, undefined, [
        navChild("hostDashboard", "/monitor/hosts"),
        navChild("redisDashboard", "/monitor/redis"),
        navChild("redisKeys", "/monitor/redis-keys"),
        navChild("apiDashboard", "/monitor/api-requests"),
        navChild("apiMonitor", "/monitor/api-request-monitor")
      ])
    ]
  },
  {
    labelKey: "console.nav.groups.tenants",
    items: [
      navItem("tenantList", Building01Icon, "/tenants"),
      navItem("tenantConfig", Settings02Icon, "/tenants/config"),
      navItem("dataSourceConfig", Database02Icon, "/tenants/data-sources")
    ]
  },
  {
    labelKey: "console.nav.groups.users",
    items: [
      navItem("organizations", HierarchyIcon, "/organizations"),
      navItem("userList", UserListIcon, "/users"),
      navItem("userGroups", UserGroupIcon, "/user-groups"),
      navItem("userRecycleBin", DeletePutBackIcon, "/users/recycle-bin")
    ]
  },
  {
    labelKey: "console.nav.groups.applications",
    items: [
      navItem("applicationList", AppWindowIcon, "/applications"),
      navItem("accessControl", LockKeyIcon, "/applications/access-control"),
      navItem("applicationRelationships", Link01Icon, "/applications/relationships")
    ]
  },
  {
    labelKey: "console.nav.groups.analytics",
    items: [
      navItem("loginLogs", Login01Icon, "/logs/login"),
      navItem("applicationLogs", File02Icon, "/logs/application"),
      navItem("accessLogs", FileSearchIcon, "/logs/access"),
      navItem("exceptionLogs", AlertCircleIcon, "/logs/exception"),
      navItem("securityLogs", FileSecurityIcon, "/logs/security"),
      navItem("systemLogs", FileValidationIcon, "/logs/system"),
      navItem("syncLogs", RefreshCwIcon, "/logs/sync")
    ]
  },
  {
    labelKey: "console.nav.groups.oauth2",
    items: [
      navItem("oauthApps", CodeIcon, "/oauth2/apps"),
      navItem("oauthPermissions", Key01Icon, "/oauth2/permissions"),
      navItem("oauthAuthorizations", Certificate01Icon, "/oauth2/authorizations"),
      navItem("oauthAudit", Audit01Icon, "/oauth2/audit")
    ]
  },
  {
    labelKey: "console.nav.groups.integrations",
    items: [
      navItem("integrationPlatforms", Plug01Icon, "/integrations/platforms"),
      navItem("integrationBindings", Link02Icon, "/integrations/bindings"),
      navItem("integrationAuthorizations", ShieldKeyIcon, "/integrations/authorizations")
    ]
  },
  {
    labelKey: "console.nav.groups.messages",
    items: [
      navItem("mgtMessages", Mail01Icon, "/messages/mgt"),
      navItem("tenantMessages", Mail02Icon, "/messages/tenant"),
      navItem("userMessages", ChatUserIcon, "/messages/user")
    ]
  },
  {
    labelKey: "console.nav.groups.verification",
    items: [
      navItem("verificationSecurity", SecurityPasswordIcon, "/verification/security"),
      navItem("smsVerification", SmartPhone01Icon, "/verification/sms"),
      navItem("emailVerification", MailAccount01Icon, "/verification/email"),
      navItem("verificationRecords", MessageDone01Icon, "/verification/records")
    ]
  },
  {
    labelKey: "console.nav.groups.sync",
    items: [
      navItem("inboundSync", Download01Icon, "/sync/inbound"),
      navItem("outboundSync", Upload01Icon, "/sync/outbound")
    ]
  },
  {
    labelKey: "console.nav.groups.system",
    items: [
      navItem("systemInfo", InformationSquareIcon, "/system/info"),
      navItem("systemParameters", SlidersHorizontalIcon, undefined, [
        navChild("globalParameters", "/system/parameters/global"),
        navChild("sessionParameters", "/system/parameters/session"),
        navChild("passwordParameters", "/system/parameters/password")
      ]),
      navItem("captchaConfig", SlidersVerticalIcon, "/system/captcha")
    ]
  }
];

export function isNavPathActive(pathname: string, to: string): boolean {
  return pathname === to || (to !== "/" && pathname.startsWith(`${to}/`));
}

export function activeNavPath(pathname: string): string | undefined {
  return mgtNavGroups
    .flatMap((group) =>
      group.items.flatMap((item) => [
        item.to,
        ...(item.children ?? []).map((child) => child.to)
      ])
    )
    .filter((to): to is string => to !== undefined && isNavPathActive(pathname, to))
    .sort((left, right) => right.length - left.length)[0];
}

export function findMgtNavItem(pathname: string): MgtNavMatch | undefined {
  let best: { length: number; match: MgtNavMatch } | undefined;
  for (const group of mgtNavGroups) {
    for (const item of group.items) {
      if (item.to && isNavPathActive(pathname, item.to)) {
        if (!best || item.to.length > best.length) {
          best = {
            length: item.to.length,
            match: { groupLabelKey: group.labelKey, labelKey: item.labelKey }
          };
        }
      }
      for (const child of item.children ?? []) {
        if (isNavPathActive(pathname, child.to) && (!best || child.to.length > best.length)) {
          best = {
            length: child.to.length,
            match: { groupLabelKey: group.labelKey, labelKey: child.labelKey }
          };
        }
      }
    }
  }
  return best?.match;
}