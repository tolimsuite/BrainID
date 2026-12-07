import type { OrganizationView, TreeNodeView } from '@brainid/api-client';

import { i18n } from '../../../i18n';
import { describeError, errorCode } from '../../../utils/errors';

export const PAGE_SIZES = [10, 20, 50];
export const STATUS_ACTIVE = 1;
export const STATUS_DISABLED = 4;
export const ROOT_PARENT_VALUE = '__root__';

const ORGANIZATION_ERROR_KEYS: Record<string, string> = {
  ORGANIZATION_NOT_FOUND: 'organizations.errors.notFound',
  ORGANIZATION_PARENT_NOT_FOUND: 'organizations.errors.parentNotFound',
  ORGANIZATION_PARENT_SELF: 'organizations.errors.parentSelf',
  ORGANIZATION_PARENT_CYCLE: 'organizations.errors.parentCycle',
  ORGANIZATION_HAS_CHILDREN: 'organizations.errors.hasChildren',
  ROOT_ORGANIZATION_DELETE: 'organizations.errors.rootDelete'
};

export type Translate = (key: string) => string;

export type FormState = {
  id?: string;
  orgCode: string;
  orgName: string;
  fullName: string;
  parentId: string;
  type: string;
  sortIndex: string;
  status: string;
  description: string;
};

export function emptyForm(): FormState {
  return {
    orgCode: '',
    orgName: '',
    fullName: '',
    parentId: '',
    type: 'Department',
    sortIndex: '1',
    status: String(STATUS_ACTIVE),
    description: ''
  };
}

export function toForm(organization: OrganizationView): FormState {
  return {
    id: organization.id,
    orgCode: organization.orgCode ?? '',
    orgName: organization.orgName ?? '',
    fullName: organization.fullName ?? '',
    parentId: organization.parentId ?? '',
    type: organization.type ?? '',
    sortIndex: String(organization.sortIndex ?? 1),
    status: String(organization.status ?? STATUS_ACTIVE),
    description: organization.description ?? ''
  };
}

export function organizationErrorMessage(error: unknown, fallback: string): string {
  const code = errorCode(error);
  const key = code ? ORGANIZATION_ERROR_KEYS[code] : undefined;
  return key ? i18n.t(key) : describeError(error, fallback);
}

export function buildParentByOrgId(treeNodes: TreeNodeView[]): Map<string, string> {
  return new Map(
    treeNodes
      .filter((node): node is TreeNodeView & { key: string } => Boolean(node.key))
      .map((node) => [node.key, node.parentKey ?? ''])
  );
}

export function buildDepthByOrgId(
  parentByOrgId: Map<string, string>,
  treeNodes: TreeNodeView[],
  rows: OrganizationView[]
): Map<string, number> {
  const depths = new Map<string, number>();

  function depthOf(id: string): number {
    let depth = 0;
    let current = id;
    const visited = new Set<string>();
    while (current && !visited.has(current) && depth < 20) {
      visited.add(current);
      const parent = parentByOrgId.get(current);
      if (!parent || parent === current || parent === '0' || parent === '-1') {
        break;
      }
      depth += 1;
      current = parent;
    }
    return depth;
  }

  for (const node of treeNodes) {
    if (node.key) {
      depths.set(node.key, depthOf(node.key));
    }
  }

  for (const organization of rows) {
    if (organization.id && !depths.has(organization.id)) {
      depths.set(organization.id, depthOf(organization.id));
    }
  }
  return depths;
}

export function buildRowsByParent(rows: OrganizationView[]): Map<string, OrganizationView[]> {
  const byParent = new Map<string, OrganizationView[]>();
  for (const organization of rows) {
    const parentId = organization.parentId;
    if (!parentId) {
      continue;
    }
    const children = byParent.get(parentId) ?? [];
    children.push(organization);
    byParent.set(parentId, children);
  }
  return byParent;
}

export function hiddenOrganizationIds(
  collapsedKeys: Set<string>,
  rowsByParent: Map<string, OrganizationView[]>
): Set<string> {
  const hidden = new Set<string>();

  function hideChildren(parentId: string) {
    for (const child of rowsByParent.get(parentId) ?? []) {
      if (!child.id) {
        continue;
      }
      hidden.add(child.id);
      hideChildren(child.id);
    }
  }

  for (const key of collapsedKeys) {
    hideChildren(key);
  }
  return hidden;
}

export type ParentOption = { value: string; label: string; depth: number };

export function buildParentItems(
  treeNodes: TreeNodeView[],
  editingId: string | undefined,
  translate: Translate
): ParentOption[] {
  const nodesByParent = new Map<string, TreeNodeView[]>();
  const keys = new Set(
    treeNodes.filter((node) => Boolean(node.key)).map((node) => node.key as string)
  );

  for (const node of treeNodes) {
    if (!node.key) {
      continue;
    }
    const parentKey =
      node.parentKey && node.parentKey !== node.key && keys.has(node.parentKey)
        ? node.parentKey
        : '';
    const children = nodesByParent.get(parentKey) ?? [];
    children.push(node);
    nodesByParent.set(parentKey, children);
  }

  const items: ParentOption[] = [
    { value: ROOT_PARENT_VALUE, label: translate('organizations.form.rootOption'), depth: 0 }
  ];
  const visited = new Set<string>();

  function visit(parentKey: string, depth: number) {
    const children = [...(nodesByParent.get(parentKey) ?? [])].sort(
      (left, right) =>
        ((left.attrs as OrganizationView | undefined)?.sortIndex ?? 0) -
          ((right.attrs as OrganizationView | undefined)?.sortIndex ?? 0) ||
        (left.codePath ?? left.title ?? '').localeCompare(right.codePath ?? right.title ?? '')
    );
    for (const node of children) {
      if (!node.key || visited.has(node.key) || node.key === editingId) {
        continue;
      }
      visited.add(node.key);
      items.push({
        value: node.key,
        label: node.title ?? node.key,
        depth
      });
      visit(node.key, depth + 1);
    }
  }

  visit('', 0);
  return items;
}

export const ORGANIZATION_TAB_IDS = [
  'basic',
  'password',
  'account',
  'security',
  'compliance',
  'advanced'
] as const;

export type OrganizationTabId = (typeof ORGANIZATION_TAB_IDS)[number];

export type SelectOption = { value: string; labelKey: string };

export const PASSWORD_TYPE_OPTIONS = [
  'plain',
  'salt',
  'sha512-salt',
  'md5-salt',
  'bcrypt',
  'pbkdf2-salt',
  'argon2id',
  'pbkdf2-django',
  'pbkdf2-sm3'
] as const;

export const PASSWORD_OPTION_KEYS = [
  'AtLeast6',
  'AtLeast8',
  'Aa123',
  'SpecialChar',
  'NoRepeat'
] as const;

export const OBFUSCATOR_TYPE_OPTIONS = ['Plain', 'AES', 'DES'] as const;

export const VIEW_RULE_OPTIONS: SelectOption[] = [
  { value: 'Public', labelKey: 'organizations.options.viewRules.public' },
  { value: 'Self', labelKey: 'organizations.options.viewRules.self' },
  { value: 'Admin', labelKey: 'organizations.options.viewRules.admin' }
];

export const MODIFY_RULE_OPTIONS: SelectOption[] = [
  { value: 'Self', labelKey: 'organizations.options.modifyRules.self' },
  { value: 'Admin', labelKey: 'organizations.options.modifyRules.admin' },
  { value: 'Immutable', labelKey: 'organizations.options.modifyRules.immutable' }
];

export const ACCOUNT_ITEM_OPTIONS: SelectOption[] = [
  { value: 'displayName', labelKey: 'organizations.options.accountItems.displayName' },
  { value: 'password', labelKey: 'organizations.options.accountItems.password' },
  { value: 'email', labelKey: 'organizations.options.accountItems.email' },
  { value: 'phone', labelKey: 'organizations.options.accountItems.phone' },
  { value: 'location', labelKey: 'organizations.options.accountItems.location' },
  { value: 'title', labelKey: 'organizations.options.accountItems.title' },
  { value: 'homepage', labelKey: 'organizations.options.accountItems.homepage' },
  { value: 'bio', labelKey: 'organizations.options.accountItems.bio' },
  { value: 'gender', labelKey: 'organizations.options.accountItems.gender' },
  { value: 'birthday', labelKey: 'organizations.options.accountItems.birthday' },
  { value: 'education', labelKey: 'organizations.options.accountItems.education' },
  { value: 'idCard', labelKey: 'organizations.options.accountItems.idCard' },
  { value: 'idCardType', labelKey: 'organizations.options.accountItems.idCardType' }
];

export const REGEX_ACCOUNT_ITEMS = new Set([
  'displayName',
  'password',
  'email',
  'phone',
  'location',
  'title',
  'homepage',
  'bio',
  'gender',
  'birthday',
  'education',
  'idCard',
  'idCardType'
]);

export const ENCRYPTED_FIELD_OPTIONS: SelectOption[] = [
  { value: 'idCard', labelKey: 'organizations.options.encryptedFields.idCard' },
  { value: 'realName', labelKey: 'organizations.options.encryptedFields.realName' },
  { value: 'birthday', labelKey: 'organizations.options.encryptedFields.birthday' },
  { value: 'location', labelKey: 'organizations.options.encryptedFields.location' },
  { value: 'address', labelKey: 'organizations.options.encryptedFields.address' },
  { value: 'managedAccounts', labelKey: 'organizations.options.encryptedFields.managedAccounts' }
];

export const CERT_FIELD_OPTIONS: SelectOption[] = [
  { value: 'CN', labelKey: 'organizations.options.certFields.cn' },
  { value: 'SERIALNUMBER', labelKey: 'organizations.options.certFields.serialNumber' },
  { value: 'Email', labelKey: 'organizations.options.certFields.email' },
  { value: 'UID', labelKey: 'organizations.options.certFields.uid' },
  { value: 'Fingerprint', labelKey: 'organizations.options.certFields.fingerprint' }
];

export const CERT_USER_FIELD_OPTIONS: SelectOption[] = [
  { value: 'name', labelKey: 'organizations.options.certUserFields.name' },
  { value: 'idCard', labelKey: 'organizations.options.certUserFields.idCard' },
  { value: 'email', labelKey: 'organizations.options.certUserFields.email' },
  { value: 'phone', labelKey: 'organizations.options.certUserFields.phone' },
  { value: 'certFingerprint', labelKey: 'organizations.options.certUserFields.certFingerprint' }
];

export const ORGANIZATION_TYPE_OPTIONS: SelectOption[] = [
  { value: 'Company', labelKey: 'organizations.options.types.company' },
  { value: 'Department', labelKey: 'organizations.options.types.department' },
  { value: 'Team', labelKey: 'organizations.options.types.team' },
  { value: 'Division', labelKey: 'organizations.options.types.division' }
];

export const MCP_APPROVAL_OPTIONS: SelectOption[] = [
  { value: 'None', labelKey: 'organizations.options.mcpApproval.none' },
  { value: 'Delete', labelKey: 'organizations.options.mcpApproval.delete' },
  { value: 'Write', labelKey: 'organizations.options.mcpApproval.write' }
];

export const TOKEN_FORMAT_OPTIONS = ['JWT', 'JWT-Empty', 'JWT-Custom', 'JWT-Standard'] as const;

export const ACCOUNT_MENU_OPTIONS: SelectOption[] = [
  { value: 'Horizontal', labelKey: 'organizations.options.accountMenu.horizontal' },
  { value: 'Vertical', labelKey: 'organizations.options.accountMenu.vertical' }
];

export const DCR_POLICY_OPTIONS: SelectOption[] = [
  { value: 'disabled', labelKey: 'organizations.options.dcrPolicy.disabled' },
  { value: 'open', labelKey: 'organizations.options.dcrPolicy.open' }
];

export type BasicProfile = {
  logo: string;
  enableDarkLogo: boolean;
  logoDark: string;
  favicon: string;
  websiteUrl: string;
  defaultAvatar: string;
  languages: string[];
  countryCodes: string[];
  userTypes: string[];
  tags: string[];
  blockedEmailDomains: string[];
  blockDisposableEmails: boolean;
  enableTour: boolean;
  disableSignin: boolean;
  disableConsole: boolean;
};

export type PasswordPolicy = {
  passwordType: string;
  passwordSalt: string;
  passwordOptions: string[];
  passwordObfuscatorType: string;
  passwordObfuscatorKey: string;
  masterPassword: string;
  defaultPassword: string;
  masterVerificationCode: string;
  passwordExpireDays: number;
  passwordHistoryCount: number;
  mfaRememberInHours: number;
};

export type AccountItem = {
  name: string;
  visible: boolean;
  tab: string;
  regex: string;
  viewRule: string;
  modifyRule: string;
};

export type SecurityPolicy = {
  inactiveTimeoutMinutes: number;
  disableInactiveUserDays: number;
  stuffingFailureThreshold: number;
  stuffingBlockMinutes: number;
  alertOnNewLocation: boolean;
  alertOnNewDevice: boolean;
  adaptiveRisk: boolean;
  riskMfaScore: number;
  riskDenyScore: number;
  impossibleTravelHours: number;
  riskTrustedNetworks: string[];
  riskBlockedCountries: string[];
  riskCountryHeader: string;
  maskSensitiveData: boolean;
  allowDataExport: boolean;
  allowAccountDeletion: boolean;
  smsDomesticOnly: boolean;
  smsPerPhoneHourly: number;
  smsPerPhoneDaily: number;
  smsPerPrefixHourly: number;
  smsDailyAlertCount: number;
  smsDailyLimit: number;
  passwordMigrationPlugin: string;
  passwordMigrationUrl: string;
  passwordMigrationSecret: string;
  certExpireAlertDays: number;
  autoRotateCerts: boolean;
  recordMcpToolCalls: boolean;
  alertEmails: string[];
};

export type CertLoginPolicy = {
  enabled: boolean;
  trustedCas: string;
  certField: string;
  userField: string;
  crlUrl: string;
  loginUrl: string;
};

export type SoDRule = {
  name: string;
  roles: string[];
  tools: string[];
};

export type EnterprisePolicy = {
  separationOfDuties: boolean;
  systemAdmins: string[];
  securityAdmins: string[];
  auditAdmins: string[];
  tamperProofRecords: boolean;
  encryptedFields: string[];
  recordConsents: boolean;
  certLogin: CertLoginPolicy;
  sodRules: SoDRule[];
  mcpApproval: string;
};

export type AdvancedPolicy = {
  defaultTokenFormat: string;
  defaultTokenFields: string[];
  isProfilePublic: boolean;
  useEmailAsUsername: boolean;
  useOrganizationIssuer: boolean;
  usePermanentAvatar: boolean;
  enableSoftDeletion: boolean;
  hasPrivilegeConsent: boolean;
  ipWhitelist: string;
  trustedDbHosts: string;
  initScore: number;
  recordRetentionDays: number;
  tokenRetentionDays: number;
  accountMenu: string;
  ldapAttributes: string[];
  enableLdapPassword: boolean;
  enableRadius: boolean;
  disableRadiusMfa: boolean;
  dcrPolicy: string;
};

export type OrganizationEditorForm = {
  id?: string;
  orgCode: string;
  orgName: string;
  fullName: string;
  parentId: string;
  type: string;
  sortIndex: string;
  status: string;
  description: string;
  contact: string;
  email: string;
  phone: string;
  fax: string;
  postalCode: string;
  country: string;
  region: string;
  locality: string;
  street: string;
  address: string;
  basicProfile: BasicProfile;
  passwordPolicy: PasswordPolicy;
  accountItems: AccountItem[];
  securityPolicy: SecurityPolicy;
  enterprisePolicy: EnterprisePolicy;
  advancedPolicy: AdvancedPolicy;
};

export function emptyBasicProfile(): BasicProfile {
  return {
    logo: '',
    enableDarkLogo: false,
    logoDark: '',
    favicon: '',
    websiteUrl: '',
    defaultAvatar: '',
    languages: [],
    countryCodes: [],
    userTypes: [],
    tags: [],
    blockedEmailDomains: [],
    blockDisposableEmails: false,
    enableTour: false,
    disableSignin: false,
    disableConsole: false
  };
}

export function emptyPasswordPolicy(): PasswordPolicy {
  return {
    passwordType: 'bcrypt',
    passwordSalt: '',
    passwordOptions: [],
    passwordObfuscatorType: 'Plain',
    passwordObfuscatorKey: '',
    masterPassword: '',
    defaultPassword: '',
    masterVerificationCode: '',
    passwordExpireDays: 0,
    passwordHistoryCount: 0,
    mfaRememberInHours: 12
  };
}

export function emptyAccountItem(): AccountItem {
  return {
    name: '',
    visible: true,
    tab: '',
    regex: '',
    viewRule: 'Public',
    modifyRule: 'Self'
  };
}

export function defaultAccountItems(): AccountItem[] {
  return ['displayName', 'email', 'phone', 'location', 'title', 'bio'].map((name) => ({
    name,
    visible: true,
    tab: '',
    regex: '',
    viewRule: name === 'phone' || name === 'location' ? 'Self' : 'Public',
    modifyRule: 'Self'
  }));
}

export function emptySecurityPolicy(): SecurityPolicy {
  return {
    inactiveTimeoutMinutes: 0,
    disableInactiveUserDays: 0,
    stuffingFailureThreshold: 0,
    stuffingBlockMinutes: 60,
    alertOnNewLocation: false,
    alertOnNewDevice: false,
    adaptiveRisk: false,
    riskMfaScore: 40,
    riskDenyScore: 100,
    impossibleTravelHours: 2,
    riskTrustedNetworks: [],
    riskBlockedCountries: [],
    riskCountryHeader: '',
    maskSensitiveData: false,
    allowDataExport: false,
    allowAccountDeletion: false,
    smsDomesticOnly: false,
    smsPerPhoneHourly: 0,
    smsPerPhoneDaily: 0,
    smsPerPrefixHourly: 0,
    smsDailyAlertCount: 0,
    smsDailyLimit: 0,
    passwordMigrationPlugin: '',
    passwordMigrationUrl: '',
    passwordMigrationSecret: '',
    certExpireAlertDays: 30,
    autoRotateCerts: false,
    recordMcpToolCalls: false,
    alertEmails: []
  };
}

export function emptyCertLoginPolicy(): CertLoginPolicy {
  return {
    enabled: false,
    trustedCas: '',
    certField: 'CN',
    userField: 'name',
    crlUrl: '',
    loginUrl: ''
  };
}

export function emptyEnterprisePolicy(): EnterprisePolicy {
  return {
    separationOfDuties: false,
    systemAdmins: [],
    securityAdmins: [],
    auditAdmins: [],
    tamperProofRecords: false,
    encryptedFields: [],
    recordConsents: false,
    certLogin: emptyCertLoginPolicy(),
    sodRules: [],
    mcpApproval: 'None'
  };
}

export function emptyAdvancedPolicy(): AdvancedPolicy {
  return {
    defaultTokenFormat: 'JWT',
    defaultTokenFields: [],
    isProfilePublic: false,
    useEmailAsUsername: false,
    useOrganizationIssuer: false,
    usePermanentAvatar: false,
    enableSoftDeletion: false,
    hasPrivilegeConsent: false,
    ipWhitelist: '',
    trustedDbHosts: '',
    initScore: 0,
    recordRetentionDays: 0,
    tokenRetentionDays: 0,
    accountMenu: 'Horizontal',
    ldapAttributes: [],
    enableLdapPassword: false,
    enableRadius: false,
    disableRadiusMfa: false,
    dcrPolicy: 'disabled'
  };
}

export function emptyOrganizationEditorForm(): OrganizationEditorForm {
  return {
    orgCode: '',
    orgName: '',
    fullName: '',
    parentId: '',
    type: 'Department',
    sortIndex: '1',
    status: String(STATUS_ACTIVE),
    description: '',
    contact: '',
    email: '',
    phone: '',
    fax: '',
    postalCode: '',
    country: '',
    region: '',
    locality: '',
    street: '',
    address: '',
    basicProfile: emptyBasicProfile(),
    passwordPolicy: emptyPasswordPolicy(),
    accountItems: defaultAccountItems(),
    securityPolicy: emptySecurityPolicy(),
    enterprisePolicy: emptyEnterprisePolicy(),
    advancedPolicy: emptyAdvancedPolicy()
  };
}

function parseObject(raw: string | undefined): Record<string, unknown> {
  if (!raw || !raw.trim()) {
    return {};
  }
  try {
    const parsed: unknown = JSON.parse(raw);
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed)
      ? (parsed as Record<string, unknown>)
      : {};
  } catch {
    return {};
  }
}

function parseArray(raw: string | undefined): unknown[] {
  if (!raw || !raw.trim()) {
    return [];
  }
  try {
    const parsed: unknown = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

function mergePolicy<T extends object>(raw: string | undefined, defaults: T): T {
  return { ...defaults, ...parseObject(raw) } as T;
}

function stringValue(value: unknown, fallback = ''): string {
  return typeof value === 'string' ? value : fallback;
}

function booleanValue(value: unknown, fallback = false): boolean {
  return typeof value === 'boolean' ? value : fallback;
}

function numberValue(value: unknown, fallback = 0): number {
  return typeof value === 'number' && Number.isFinite(value) ? value : fallback;
}

function stringValues(value: unknown): string[] {
  return Array.isArray(value)
    ? value.filter((item): item is string => typeof item === 'string' && item.length > 0)
    : [];
}

function normalizeBasicProfile(raw: string | undefined): BasicProfile {
  const value = mergePolicy(raw, emptyBasicProfile());
  return {
    logo: stringValue(value.logo),
    enableDarkLogo: booleanValue(value.enableDarkLogo),
    logoDark: stringValue(value.logoDark),
    favicon: stringValue(value.favicon),
    websiteUrl: stringValue(value.websiteUrl),
    defaultAvatar: stringValue(value.defaultAvatar),
    languages: stringValues(value.languages),
    countryCodes: stringValues(value.countryCodes),
    userTypes: stringValues(value.userTypes),
    tags: stringValues(value.tags),
    blockedEmailDomains: stringValues(value.blockedEmailDomains),
    blockDisposableEmails: booleanValue(value.blockDisposableEmails),
    enableTour: booleanValue(value.enableTour),
    disableSignin: booleanValue(value.disableSignin),
    disableConsole: booleanValue(value.disableConsole)
  };
}

function normalizePasswordPolicy(raw: string | undefined): PasswordPolicy {
  const defaults = emptyPasswordPolicy();
  const value = mergePolicy(raw, defaults);
  return {
    passwordType: stringValue(value.passwordType, defaults.passwordType),
    passwordSalt: stringValue(value.passwordSalt),
    passwordOptions: stringValues(value.passwordOptions),
    passwordObfuscatorType: stringValue(
      value.passwordObfuscatorType,
      defaults.passwordObfuscatorType
    ),
    passwordObfuscatorKey: stringValue(value.passwordObfuscatorKey),
    masterPassword: stringValue(value.masterPassword),
    defaultPassword: stringValue(value.defaultPassword),
    masterVerificationCode: stringValue(value.masterVerificationCode),
    passwordExpireDays: numberValue(value.passwordExpireDays),
    passwordHistoryCount: numberValue(value.passwordHistoryCount),
    mfaRememberInHours: numberValue(value.mfaRememberInHours, defaults.mfaRememberInHours)
  };
}

function normalizeAccountItems(raw: string | undefined): AccountItem[] {
  return parseArray(raw)
    .filter((item): item is Record<string, unknown> => Boolean(item) && typeof item === 'object')
    .map((item) => ({
      name: stringValue(item.name),
      visible: booleanValue(item.visible, true),
      tab: stringValue(item.tab),
      regex: stringValue(item.regex),
      viewRule: stringValue(item.viewRule, 'Public'),
      modifyRule: stringValue(item.modifyRule, 'Self')
    }))
    .filter((item) => item.name.length > 0);
}

function normalizeSecurityPolicy(raw: string | undefined): SecurityPolicy {
  const defaults = emptySecurityPolicy();
  const value = mergePolicy(raw, defaults);
  return {
    inactiveTimeoutMinutes: numberValue(value.inactiveTimeoutMinutes),
    disableInactiveUserDays: numberValue(value.disableInactiveUserDays),
    stuffingFailureThreshold: numberValue(value.stuffingFailureThreshold),
    stuffingBlockMinutes: numberValue(value.stuffingBlockMinutes, defaults.stuffingBlockMinutes),
    alertOnNewLocation: booleanValue(value.alertOnNewLocation),
    alertOnNewDevice: booleanValue(value.alertOnNewDevice),
    adaptiveRisk: booleanValue(value.adaptiveRisk),
    riskMfaScore: numberValue(value.riskMfaScore, defaults.riskMfaScore),
    riskDenyScore: numberValue(value.riskDenyScore, defaults.riskDenyScore),
    impossibleTravelHours: numberValue(value.impossibleTravelHours, defaults.impossibleTravelHours),
    riskTrustedNetworks: stringValues(value.riskTrustedNetworks),
    riskBlockedCountries: stringValues(value.riskBlockedCountries),
    riskCountryHeader: stringValue(value.riskCountryHeader),
    maskSensitiveData: booleanValue(value.maskSensitiveData),
    allowDataExport: booleanValue(value.allowDataExport),
    allowAccountDeletion: booleanValue(value.allowAccountDeletion),
    smsDomesticOnly: booleanValue(value.smsDomesticOnly),
    smsPerPhoneHourly: numberValue(value.smsPerPhoneHourly),
    smsPerPhoneDaily: numberValue(value.smsPerPhoneDaily),
    smsPerPrefixHourly: numberValue(value.smsPerPrefixHourly),
    smsDailyAlertCount: numberValue(value.smsDailyAlertCount),
    smsDailyLimit: numberValue(value.smsDailyLimit),
    passwordMigrationPlugin: stringValue(value.passwordMigrationPlugin),
    passwordMigrationUrl: stringValue(value.passwordMigrationUrl),
    passwordMigrationSecret: stringValue(value.passwordMigrationSecret),
    certExpireAlertDays: numberValue(value.certExpireAlertDays, defaults.certExpireAlertDays),
    autoRotateCerts: booleanValue(value.autoRotateCerts),
    recordMcpToolCalls: booleanValue(value.recordMcpToolCalls),
    alertEmails: stringValues(value.alertEmails)
  };
}

function normalizeEnterprisePolicy(raw: string | undefined): EnterprisePolicy {
  const defaults = emptyEnterprisePolicy();
  const value = mergePolicy(raw, defaults);
  const certLoginRaw =
    value.certLogin && typeof value.certLogin === 'object'
      ? (value.certLogin as Record<string, unknown>)
      : {};
  const certDefaults = emptyCertLoginPolicy();
  return {
    separationOfDuties: booleanValue(value.separationOfDuties),
    systemAdmins: stringValues(value.systemAdmins),
    securityAdmins: stringValues(value.securityAdmins),
    auditAdmins: stringValues(value.auditAdmins),
    tamperProofRecords: booleanValue(value.tamperProofRecords),
    encryptedFields: stringValues(value.encryptedFields),
    recordConsents: booleanValue(value.recordConsents),
    certLogin: {
      enabled: booleanValue(certLoginRaw.enabled),
      trustedCas: stringValue(certLoginRaw.trustedCas),
      certField: stringValue(certLoginRaw.certField, certDefaults.certField),
      userField: stringValue(certLoginRaw.userField, certDefaults.userField),
      crlUrl: stringValue(certLoginRaw.crlUrl),
      loginUrl: stringValue(certLoginRaw.loginUrl)
    },
    sodRules: (Array.isArray(value.sodRules) ? value.sodRules : [])
      .filter((item): item is SoDRule => Boolean(item) && typeof item === 'object')
      .map((item) => ({
        name: stringValue(item.name),
        roles: stringValues(item.roles),
        tools: stringValues(item.tools)
      })),
    mcpApproval: stringValue(value.mcpApproval) || defaults.mcpApproval
  };
}

function normalizeAdvancedPolicy(raw: string | undefined): AdvancedPolicy {
  const defaults = emptyAdvancedPolicy();
  const value = mergePolicy(raw, defaults);
  return {
    defaultTokenFormat: stringValue(value.defaultTokenFormat, defaults.defaultTokenFormat),
    defaultTokenFields: stringValues(value.defaultTokenFields),
    isProfilePublic: booleanValue(value.isProfilePublic),
    useEmailAsUsername: booleanValue(value.useEmailAsUsername),
    useOrganizationIssuer: booleanValue(value.useOrganizationIssuer),
    usePermanentAvatar: booleanValue(value.usePermanentAvatar),
    enableSoftDeletion: booleanValue(value.enableSoftDeletion),
    hasPrivilegeConsent: booleanValue(value.hasPrivilegeConsent),
    ipWhitelist: stringValue(value.ipWhitelist),
    trustedDbHosts: stringValue(value.trustedDbHosts),
    initScore: numberValue(value.initScore),
    recordRetentionDays: numberValue(value.recordRetentionDays),
    tokenRetentionDays: numberValue(value.tokenRetentionDays),
    accountMenu: stringValue(value.accountMenu, defaults.accountMenu),
    ldapAttributes: stringValues(value.ldapAttributes),
    enableLdapPassword: booleanValue(value.enableLdapPassword),
    enableRadius: booleanValue(value.enableRadius),
    disableRadiusMfa: booleanValue(value.disableRadiusMfa),
    dcrPolicy: stringValue(value.dcrPolicy, defaults.dcrPolicy)
  };
}

export function toOrganizationEditorForm(organization: OrganizationView): OrganizationEditorForm {
  return {
    id: organization.id,
    orgCode: organization.orgCode ?? '',
    orgName: organization.orgName ?? '',
    fullName: organization.fullName ?? '',
    parentId: organization.parentId ?? '',
    type: organization.type ?? '',
    sortIndex: String(organization.sortIndex ?? 1),
    status: String(organization.status ?? STATUS_ACTIVE),
    description: organization.description ?? '',
    contact: organization.contact ?? '',
    email: organization.email ?? '',
    phone: organization.phone ?? '',
    fax: organization.fax ?? '',
    postalCode: organization.postalCode ?? '',
    country: organization.country ?? '',
    region: organization.region ?? '',
    locality: organization.locality ?? '',
    street: organization.street ?? '',
    address: organization.address ?? '',
    basicProfile: normalizeBasicProfile(organization.basicProfile),
    passwordPolicy: normalizePasswordPolicy(organization.passwordPolicy),
    accountItems: normalizeAccountItems(organization.accountItems),
    securityPolicy: normalizeSecurityPolicy(organization.securityPolicy),
    enterprisePolicy: normalizeEnterprisePolicy(organization.enterprisePolicy),
    advancedPolicy: normalizeAdvancedPolicy(organization.advancedPolicy)
  };
}

export function toOrganizationPayload(form: OrganizationEditorForm): OrganizationView {
  return {
    id: form.id,
    orgCode: form.orgCode.trim(),
    orgName: form.orgName.trim(),
    fullName: form.fullName.trim() || undefined,
    parentId: form.parentId || undefined,
    type: form.type.trim() || undefined,
    sortIndex: Number(form.sortIndex) || 0,
    status: Number(form.status),
    description: form.description.trim() || undefined,
    contact: form.contact.trim() || undefined,
    email: form.email.trim() || undefined,
    phone: form.phone.trim() || undefined,
    fax: form.fax.trim() || undefined,
    postalCode: form.postalCode.trim() || undefined,
    country: form.country.trim() || undefined,
    region: form.region.trim() || undefined,
    locality: form.locality.trim() || undefined,
    street: form.street.trim() || undefined,
    address: form.address.trim() || undefined,
    basicProfile: JSON.stringify(form.basicProfile),
    passwordPolicy: JSON.stringify(form.passwordPolicy),
    accountItems: JSON.stringify(form.accountItems.filter((item) => item.name.trim().length > 0)),
    securityPolicy: JSON.stringify(form.securityPolicy),
    enterprisePolicy: JSON.stringify(form.enterprisePolicy),
    advancedPolicy: JSON.stringify(form.advancedPolicy)
  };
}
