import http from 'node:http';

const port = Number(process.env.MOCK_PORT ?? 9000);
const appOrigin = process.env.MOCK_APP_ORIGIN ?? 'http://localhost:4200';
const REFRESH_COOKIE = 'BRAINID_REFRESH_TOKEN';
const REFRESH_COOKIE_MAX_AGE = 86400;
const state = {
  remembered: false,
  authorities: ['ROLE_USER', 'ROLE_ADMINISTRATORS']
};

const quickActions = [
  {
    id: 'quick-1',
    label: '用户管理',
    description: '查看和管理用户',
    icon: 'users',
    target: '/users/list',
    type: 'INTERNAL',
    sortIndex: 0,
    createdBy: 'demo',
    createdDate: '2026-12-01T08:00:00Z',
    modifiedBy: null,
    modifiedDate: null
  },
  {
    id: 'quick-2',
    label: '风险控制',
    description: '查看登录风险与规则',
    icon: 'shield',
    target: '/security/risk',
    type: 'INTERNAL',
    sortIndex: 1,
    createdBy: 'demo',
    createdDate: '2026-12-01T08:05:00Z',
    modifiedBy: null,
    modifiedDate: null
  },
  {
    id: 'quick-3',
    label: '系统配置',
    description: '机构与品牌配置',
    icon: 'settings',
    target: '/configuration/system',
    type: 'INTERNAL',
    sortIndex: 2,
    createdBy: 'demo',
    createdDate: '2026-12-01T08:10:00Z',
    modifiedBy: null,
    modifiedDate: null
  }
];
let quickActionSequence = 3;

function refreshCookie(value, maxAge = REFRESH_COOKIE_MAX_AGE) {
  return `${REFRESH_COOKIE}=${value}; Path=/; Max-Age=${maxAge}; HttpOnly; SameSite=Lax`;
}

function readCookie(request, name) {
  const header = request.headers.cookie ?? '';
  for (const part of header.split(';')) {
    const separator = part.indexOf('=');
    if (separator < 0) {
      continue;
    }
    if (part.slice(0, separator).trim() === name) {
      return part.slice(separator + 1).trim();
    }
  }
  return null;
}

function token(overrides = {}) {
  return {
    twoFactor: 0,
    ticket: 'mock-ticket',
    type: 'Bearer',
    token: 'mock-access-token',
    refresh_token: 'mock-refresh-token',
    expired: 3600,
    remeberMe: 'false',
    id: 'mock-user',
    name: 'Mock User',
    username: 'demo',
    displayName: '演示账号',
    email: 'demo@example.com',
    instId: 'mock-inst',
    instName: 'BrainID',
    passwordSetType: 0,
    authorities: ['ROLE_USER'],
    ...overrides
  };
}

function authoritiesFor(username) {
  return username === 'user' ? ['ROLE_USER'] : ['ROLE_USER', 'ROLE_ADMINISTRATORS'];
}

function isAdministrator(authorities = state.authorities) {
  return authorities.includes('ROLE_ADMINISTRATORS');
}

function envelope(data) {
  return JSON.stringify({ code: 0, message: 'ok', data });
}

function legacyEnvelope(data) {
  return JSON.stringify({ code: 2, message: null, data });
}

function failure(message) {
  return JSON.stringify({ code: 2, message, data: null });
}

const organizations = [
  {
    id: 'org-1',
    orgCode: 'HQ',
    orgName: 'Headquarters',
    fullName: 'BrainID Headquarters',
    parentId: '',
    parentName: '',
    type: 'Company',
    status: 1,
    sortIndex: 1,
    description: 'BrainID head office',
    createdDate: '2026-01-05 09:00:00',
    modifiedDate: '2026-12-04 09:30:00'
  },
  {
    id: 'org-2',
    orgCode: 'RND',
    orgName: '研发中心',
    fullName: 'BrainID 研发中心',
    parentId: 'org-1',
    parentName: 'Headquarters',
    type: 'Department',
    status: 1,
    sortIndex: 2,
    description: 'Product and engineering',
    createdDate: '2026-02-11 10:00:00',
    modifiedDate: '2026-12-03 16:20:00'
  },
  {
    id: 'org-3',
    orgCode: 'FIN',
    orgName: '财务部',
    fullName: 'BrainID 财务部',
    parentId: 'org-1',
    parentName: 'Headquarters',
    type: 'Department',
    status: 1,
    sortIndex: 3,
    description: 'Finance and accounting',
    createdDate: '2026-02-11 10:10:00',
    modifiedDate: '2026-12-02 14:05:00'
  },
  {
    id: 'org-4',
    orgCode: 'OPS',
    orgName: '运维部',
    fullName: 'BrainID 运维部',
    parentId: 'org-1',
    parentName: 'Headquarters',
    type: 'Department',
    status: 1,
    sortIndex: 4,
    description: 'Platform operations',
    createdDate: '2026-02-12 09:10:00',
    modifiedDate: '2026-12-01 11:45:00'
  },
  {
    id: 'org-5',
    orgCode: 'MKT',
    orgName: '市场部',
    fullName: 'BrainID 市场部',
    parentId: 'org-1',
    parentName: 'Headquarters',
    type: 'Department',
    status: 4,
    sortIndex: 5,
    description: 'Marketing and communications',
    createdDate: '2026-03-08 13:00:00',
    modifiedDate: '2026-11-28 10:00:00'
  }
];
let organizationSequence = organizations.length;

organizations[0].basicProfile = JSON.stringify({
  logo: 'https://cdn.brainid.example/branding/logo.svg',
  enableDarkLogo: false,
  logoDark: '',
  favicon: 'https://cdn.brainid.example/branding/favicon.ico',
  websiteUrl: 'https://brainid.example',
  defaultAvatar: '',
  languages: ['zh-CN', 'en'],
  countryCodes: ['CN', 'US'],
  userTypes: ['employee', 'contractor'],
  tags: ['headquarters'],
  blockedEmailDomains: ['mailinator.com'],
  blockDisposableEmails: true,
  enableTour: true,
  disableSignin: false,
  disableConsole: false
});
organizations[0].passwordPolicy = JSON.stringify({
  passwordType: 'bcrypt',
  passwordSalt: '',
  passwordOptions: ['AtLeast8', 'Aa123'],
  passwordObfuscatorType: 'Plain',
  passwordObfuscatorKey: '',
  masterPassword: '',
  defaultPassword: '',
  masterVerificationCode: '',
  passwordExpireDays: 90,
  passwordHistoryCount: 5,
  mfaRememberInHours: 12
});
organizations[0].accountItems = JSON.stringify([
  {
    name: 'displayName',
    visible: true,
    tab: '',
    regex: '',
    viewRule: 'Public',
    modifyRule: 'Self'
  },
  { name: 'email', visible: true, tab: '', regex: '', viewRule: 'Public', modifyRule: 'Self' },
  { name: 'phone', visible: true, tab: '', regex: '', viewRule: 'Self', modifyRule: 'Self' }
]);
organizations[0].securityPolicy = JSON.stringify({
  inactiveTimeoutMinutes: 30,
  disableInactiveUserDays: 0,
  stuffingFailureThreshold: 10,
  stuffingBlockMinutes: 60,
  alertOnNewLocation: true,
  alertOnNewDevice: true,
  adaptiveRisk: true,
  riskMfaScore: 40,
  riskDenyScore: 100,
  impossibleTravelHours: 2,
  riskTrustedNetworks: ['10.0.0.0/8'],
  riskBlockedCountries: [],
  riskCountryHeader: 'CF-IPCountry',
  maskSensitiveData: true,
  allowDataExport: true,
  allowAccountDeletion: false,
  smsDomesticOnly: true,
  smsPerPhoneHourly: 5,
  smsPerPhoneDaily: 20,
  smsPerPrefixHourly: 100,
  smsDailyAlertCount: 200,
  smsDailyLimit: 1000,
  passwordMigrationPlugin: '',
  passwordMigrationUrl: '',
  passwordMigrationSecret: '',
  certExpireAlertDays: 30,
  autoRotateCerts: true,
  recordMcpToolCalls: false,
  alertEmails: ['security@brainid.example']
});
organizations[0].enterprisePolicy = JSON.stringify({
  separationOfDuties: false,
  systemAdmins: [],
  securityAdmins: [],
  auditAdmins: [],
  tamperProofRecords: true,
  encryptedFields: ['idCard', 'realName'],
  recordConsents: true,
  certLogin: {
    enabled: false,
    trustedCas: '',
    certField: 'CN',
    userField: 'name',
    crlUrl: '',
    loginUrl: ''
  },
  sodRules: [],
  mcpApproval: 'Delete'
});
organizations[0].advancedPolicy = JSON.stringify({
  defaultTokenFormat: 'JWT',
  defaultTokenFields: ['signinMethod', 'provider'],
  isProfilePublic: true,
  useEmailAsUsername: false,
  useOrganizationIssuer: true,
  usePermanentAvatar: false,
  enableSoftDeletion: true,
  hasPrivilegeConsent: false,
  ipWhitelist: '',
  trustedDbHosts: '',
  initScore: 0,
  recordRetentionDays: 365,
  tokenRetentionDays: 30,
  accountMenu: 'Horizontal',
  ldapAttributes: ['uid', 'mail'],
  enableLdapPassword: false,
  enableRadius: false,
  disableRadiusMfa: false,
  dcrPolicy: 'disabled'
});

function organizationTimestamp() {
  return new Date().toISOString().slice(0, 19).replace('T', ' ');
}

function organizationTree() {
  const nodes = organizations.map((organization) => ({
    key: organization.id,
    title: organization.orgName,
    code: organization.orgCode,
    codePath: organization.orgCode,
    namePath: organization.orgName,
    parentKey: organization.parentId || undefined,
    parentTitle: organization.parentName || undefined,
    leaf: !organizations.some((child) => child.parentId === organization.id),
    expanded: true
  }));
  return {
    nodeCount: nodes.length,
    nodes,
    rootNode: nodes.find((node) => node.key === 'org-1')
  };
}

function organizationPage(searchParams) {
  const pageNumber = Math.max(1, Number(searchParams.get('pageNumber') ?? 1));
  const pageSize = Math.max(1, Number(searchParams.get('pageSize') ?? 20));
  const keyword = (searchParams.get('orgName') ?? '').trim().toLowerCase();
  const filtered = organizations
    .filter((organization) => {
      if (!keyword) {
        return true;
      }
      return [organization.orgName, organization.orgCode, organization.fullName]
        .filter(Boolean)
        .some((value) => value.toLowerCase().includes(keyword));
    })
    .sort((left, right) => left.sortIndex - right.sortIndex);
  const start = (pageNumber - 1) * pageSize;
  return {
    page: pageNumber,
    records: filtered.slice(start, start + pageSize).length,
    rows: filtered.slice(start, start + pageSize),
    total: filtered.length,
    totalPage: Math.max(1, Math.ceil(filtered.length / pageSize))
  };
}

const groups = [
  {
    id: 'ROLE_ALL_USER',
    groupCode: 'ROLE_ALL_USER',
    groupName: '所有用户',
    description: 'Built-in group containing every user',
    status: 1,
    isdefault: 1,
    modifiedDate: '2026-12-01 09:00:00'
  },
  {
    id: 'ROLE_ADMINISTRATORS',
    groupCode: 'ROLE_ADMINISTRATORS',
    groupName: '管理员',
    description: 'Built-in administrator group',
    status: 1,
    isdefault: 1,
    modifiedDate: '2026-12-01 09:00:00'
  },
  {
    id: 'group-1',
    groupCode: 'RND_TEAM',
    groupName: '研发团队',
    description: 'Product and engineering team',
    status: 1,
    isdefault: 0,
    modifiedDate: '2026-12-04 09:20:00'
  },
  {
    id: 'group-2',
    groupCode: 'FIN_TEAM',
    groupName: '财务团队',
    description: 'Finance team',
    status: 1,
    isdefault: 0,
    modifiedDate: '2026-12-03 15:40:00'
  },
  {
    id: 'group-3',
    groupCode: 'OPS_TEAM',
    groupName: '运维团队',
    description: 'Operations team',
    status: 4,
    isdefault: 0,
    modifiedDate: '2026-11-30 11:10:00'
  }
];
let groupSequence = groups.length;
for (const group of groups) {
  group.category = group.id === 'ROLE_ALL_USER' ? 'dynamic' : 'static';
  group.orgIdsList = group.orgIdsList ?? '';
}

function groupTimestamp() {
  return new Date().toISOString().slice(0, 19).replace('T', ' ');
}

function groupPage(searchParams) {
  const pageNumber = Math.max(1, Number(searchParams.get('pageNumber') ?? 1));
  const pageSize = Math.max(1, Number(searchParams.get('pageSize') ?? 20));
  const keyword = (searchParams.get('groupName') ?? '').trim().toLowerCase();
  const filtered = groups
    .filter((group) => !keyword || group.groupName.toLowerCase().includes(keyword))
    .sort((left, right) => left.groupName.localeCompare(right.groupName));
  const start = (pageNumber - 1) * pageSize;
  return {
    page: pageNumber,
    records: filtered.slice(start, start + pageSize).length,
    rows: filtered.slice(start, start + pageSize),
    total: filtered.length,
    totalPage: Math.max(1, Math.ceil(filtered.length / pageSize))
  };
}

const userTags = [
  {
    id: 'tag-1',
    name: '研发',
    color: '#2563eb',
    status: 1,
    createdBy: 'admin',
    createdDate: '2026-11-20 09:00:00'
  },
  {
    id: 'tag-2',
    name: '财务',
    color: '#16a34a',
    status: 1,
    createdBy: 'admin',
    createdDate: '2026-11-21 10:00:00'
  },
  {
    id: 'tag-3',
    name: '外包',
    color: '#f97316',
    status: 1,
    createdBy: 'admin',
    createdDate: '2026-11-22 11:00:00'
  }
];
let userTagSequence = userTags.length;
const userTagAssignments = [
  { userId: 'user-1', tagId: 'tag-1' },
  { userId: 'user-2', tagId: 'tag-1' },
  { userId: 'user-3', tagId: 'tag-2' },
  { userId: 'user-4', tagId: 'tag-3' }
];

const invitations = [
  {
    id: 'inv-1',
    email: 'new.hire@brainid.test',
    orgId: 'org-2',
    status: 'PENDING',
    expires: '2026-12-10T09:00:00Z',
    invitedBy: 'admin',
    createdDate: '2026-12-07T09:00:00Z',
    acceptedDate: null
  },
  {
    id: 'inv-2',
    email: 'contractor@brainid.test',
    orgId: 'org-4',
    status: 'ACCEPTED',
    expires: '2026-12-09T14:30:00Z',
    invitedBy: 'admin',
    createdDate: '2026-12-02T14:30:00Z',
    acceptedDate: '2026-12-03T08:15:00Z'
  }
];
let invitationSequence = invitations.length;

function invitationWithOrganization(invitation) {
  const organization = organizations.find((item) => item.id === invitation.orgId);
  return { ...invitation, orgName: organization?.orgName ?? null };
}

const applications = [
  {
    id: 'app-1',
    appName: 'BrainID OAuth',
    category: 'Identity',
    protocol: 'OAuth_v2.0',
    loginUrl: 'https://oauth.tolim.cn',
    description: 'Unified sign-on portal',
    vendor: 'TOLIM',
    vendorUrl: 'https://tolim.cn',
    status: 1,
    sortIndex: 1,
    logoutType: 1,
    isExtendAttr: 0,
    isSignature: 0,
    isAdapter: 0,
    visible: 1,
    modifiedDate: '2026-12-04 09:00:00'
  },
  {
    id: 'app-2',
    appName: 'Order Center',
    category: 'Business',
    protocol: 'OAuth_v2.0',
    loginUrl: 'https://order.tolim.cn',
    description: 'Order management application',
    vendor: 'TOLIM',
    vendorUrl: 'https://tolim.cn',
    status: 1,
    sortIndex: 2,
    logoutType: 1,
    isExtendAttr: 1,
    isSignature: 0,
    isAdapter: 0,
    visible: 1,
    modifiedDate: '2026-12-03 14:30:00'
  },
  {
    id: 'app-3',
    appName: 'Finance Portal',
    category: 'Business',
    protocol: 'SAML_v2.0',
    loginUrl: 'https://finance.tolim.cn',
    description: 'Finance and accounting portal',
    vendor: 'TOLIM',
    vendorUrl: 'https://tolim.cn',
    status: 1,
    sortIndex: 3,
    logoutType: 2,
    isExtendAttr: 0,
    isSignature: 1,
    isAdapter: 0,
    visible: 1,
    modifiedDate: '2026-12-02 11:20:00'
  },
  {
    id: 'app-4',
    appName: 'HR Portal',
    category: 'Internal',
    protocol: 'OAuth_v2.0',
    loginUrl: 'https://hr.tolim.cn',
    description: 'Human resources portal',
    vendor: 'TOLIM',
    vendorUrl: 'https://tolim.cn',
    status: 4,
    sortIndex: 4,
    logoutType: 2,
    isExtendAttr: 1,
    isSignature: 0,
    isAdapter: 1,
    visible: 0,
    modifiedDate: '2026-11-30 16:00:00'
  }
];
let applicationSequence = applications.length;

function applicationTimestamp() {
  return new Date().toISOString().slice(0, 19).replace('T', ' ');
}

function applicationPage(searchParams) {
  const pageNumber = Math.max(1, Number(searchParams.get('pageNumber') ?? 1));
  const pageSize = Math.max(1, Number(searchParams.get('pageSize') ?? 20));
  const keyword = (searchParams.get('appName') ?? '').trim().toLowerCase();
  const status = searchParams.get('status');
  const filtered = applications
    .filter((application) => {
      if (keyword && !application.appName.toLowerCase().includes(keyword)) {
        return false;
      }
      return !status || String(application.status) === status;
    })
    .sort((left, right) => left.appName.localeCompare(right.appName));
  const start = (pageNumber - 1) * pageSize;
  return {
    page: pageNumber,
    records: filtered.slice(start, start + pageSize).length,
    rows: filtered.slice(start, start + pageSize),
    total: filtered.length,
    totalPage: Math.max(1, Math.ceil(filtered.length / pageSize))
  };
}

const resources = [
  {
    id: 'res-1',
    appId: 'app-1',
    appName: 'BrainID OAuth',
    resourceName: '统一登录页',
    permission: 'menu:oauth:login',
    resourceType: 'MENU',
    resourceUrl: '/login',
    resourceAction: null,
    description: 'Unified sign-in page',
    status: '1',
    modifiedDate: '2026-12-04 09:00:00'
  },
  {
    id: 'res-2',
    appId: 'app-1',
    appName: 'BrainID OAuth',
    resourceName: '获取登录配置',
    permission: 'api:oauth:login:get',
    resourceType: 'API',
    resourceUrl: '/sign/login/get',
    resourceAction: 'GET',
    description: 'Read sign-in configuration',
    status: '1',
    modifiedDate: '2026-12-04 09:00:00'
  },
  {
    id: 'res-3',
    appId: 'app-1',
    appName: 'BrainID OAuth',
    resourceName: '退出登录',
    permission: 'api:oauth:logout',
    resourceType: 'API',
    resourceUrl: '/sign/logout',
    resourceAction: 'GET',
    description: 'Terminate the current session',
    status: '1',
    modifiedDate: '2026-12-03 17:20:00'
  },
  {
    id: 'res-4',
    appId: 'app-2',
    appName: 'Order Center',
    resourceName: '订单列表',
    permission: 'api:order:read',
    resourceType: 'API',
    resourceUrl: '/api/orders',
    resourceAction: 'GET',
    description: 'Read orders',
    status: '1',
    modifiedDate: '2026-12-03 11:30:00'
  },
  {
    id: 'res-5',
    appId: 'app-2',
    appName: 'Order Center',
    resourceName: '订单退款',
    permission: 'api:order:refund',
    resourceType: 'API',
    resourceUrl: '/api/orders/*/refund',
    resourceAction: 'POST',
    description: 'Refund an order',
    status: '1',
    modifiedDate: '2026-12-03 11:30:00'
  },
  {
    id: 'res-6',
    appId: 'app-2',
    appName: 'Order Center',
    resourceName: '订单数据集',
    permission: 'dataset:order',
    resourceType: 'DATASET',
    resourceUrl: null,
    resourceAction: null,
    description: 'Order dataset permissions',
    status: '4',
    modifiedDate: '2026-12-02 10:10:00'
  }
];
let resourceSequence = resources.length;

function resourceTimestamp() {
  return new Date().toISOString().slice(0, 19).replace('T', ' ');
}

function resourcePage(searchParams) {
  const appId = searchParams.get('appId');
  const pageNumber = Math.max(1, Number(searchParams.get('pageNumber') ?? 1));
  const pageSize = Math.max(1, Number(searchParams.get('pageSize') ?? 20));
  const keyword = (searchParams.get('resourceName') ?? '').trim().toLowerCase();
  const resourceType = searchParams.get('resourceType');
  const filtered = resources
    .filter((resource) => !appId || resource.appId === appId)
    .filter((resource) => !resourceType || resource.resourceType === resourceType)
    .filter(
      (resource) =>
        !keyword ||
        [resource.resourceName, resource.permission]
          .filter(Boolean)
          .some((value) => value.toLowerCase().includes(keyword))
    )
    .sort((left, right) => left.resourceName.localeCompare(right.resourceName));
  const start = (pageNumber - 1) * pageSize;
  return {
    page: pageNumber,
    records: filtered.slice(start, start + pageSize).length,
    rows: filtered.slice(start, start + pageSize),
    total: filtered.length,
    totalPage: Math.max(1, Math.ceil(filtered.length / pageSize))
  };
}

const roles = [
  {
    id: 'ROLE_ALL_USER',
    roleCode: 'ROLE_ALL_USER',
    roleName: '所有用户',
    description: 'Built-in role containing every user',
    status: 1,
    isdefault: 1,
    modifiedDate: '2026-12-01 09:00:00'
  },
  {
    id: 'ROLE_ADMINISTRATORS',
    roleCode: 'ROLE_ADMINISTRATORS',
    roleName: '管理员',
    description: 'Built-in administrator role',
    status: 1,
    isdefault: 1,
    modifiedDate: '2026-12-01 09:00:00'
  },
  {
    id: 'role-1',
    roleCode: 'AUDITOR',
    roleName: '审计员',
    description: 'Read-only audit access',
    status: 1,
    isdefault: 0,
    modifiedDate: '2026-12-04 10:00:00'
  },
  {
    id: 'role-2',
    roleCode: 'APP_MANAGER',
    roleName: '应用管理员',
    description: 'Manage applications and manifests',
    status: 1,
    isdefault: 0,
    modifiedDate: '2026-12-03 15:00:00'
  },
  {
    id: 'role-3',
    roleCode: 'GUEST',
    roleName: '访客',
    description: 'Limited guest access',
    status: 4,
    isdefault: 0,
    modifiedDate: '2026-11-30 09:00:00'
  }
];
let roleSequence = roles.length;

const roleMembers = [
  {
    id: 'rm-1',
    roleId: 'role-1',
    roleName: '审计员',
    memberId: 'user-1',
    memberName: '系统管理员',
    username: 'admin',
    type: 'USER',
    createdDate: '2026-12-01 10:00:00'
  },
  {
    id: 'rm-2',
    roleId: 'role-1',
    roleName: '审计员',
    memberId: 'user-2',
    memberName: 'Alice Chen',
    username: 'alice',
    type: 'USER',
    createdDate: '2026-12-01 10:10:00'
  },
  {
    id: 'rm-3',
    roleId: 'role-2',
    roleName: '应用管理员',
    memberId: 'user-3',
    memberName: 'Bob Liu',
    username: 'bob',
    type: 'USER',
    createdDate: '2026-12-02 11:00:00'
  }
];
let roleMemberSequence = roleMembers.length;

function roleTimestamp() {
  return new Date().toISOString().slice(0, 19).replace('T', ' ');
}

function rolePage(searchParams) {
  const pageNumber = Math.max(1, Number(searchParams.get('pageNumber') ?? 1));
  const pageSize = Math.max(1, Number(searchParams.get('pageSize') ?? 20));
  const keyword = (searchParams.get('roleName') ?? '').trim().toLowerCase();
  const status = searchParams.get('status');
  const filtered = roles
    .filter((role) => {
      if (keyword && !role.roleName.toLowerCase().includes(keyword)) {
        return false;
      }
      return !status || String(role.status) === status;
    })
    .sort((left, right) => left.roleName.localeCompare(right.roleName));
  const start = (pageNumber - 1) * pageSize;
  return {
    page: pageNumber,
    records: filtered.slice(start, start + pageSize).length,
    rows: filtered.slice(start, start + pageSize),
    total: filtered.length,
    totalPage: Math.max(1, Math.ceil(filtered.length / pageSize))
  };
}

function roleMemberPage(searchParams) {
  const roleId = searchParams.get('roleId');
  const keyword = (searchParams.get('memberName') ?? '').trim().toLowerCase();
  const filtered = roleMembers.filter((member) => {
    if (roleId && member.roleId !== roleId) {
      return false;
    }
    return (
      !keyword ||
      [member.memberName, member.username]
        .filter(Boolean)
        .some((value) => value.toLowerCase().includes(keyword))
    );
  });
  return {
    page: 1,
    records: filtered.length,
    rows: filtered,
    total: filtered.length,
    totalPage: 1
  };
}

function roleMemberCandidates(searchParams) {
  const roleId = searchParams.get('roleId');
  const keyword = (searchParams.get('memberName') ?? '').trim().toLowerCase();
  const existing = new Set(
    roleMembers.filter((member) => member.roleId === roleId).map((member) => member.memberId)
  );
  const rows = users
    .filter((user) => !existing.has(user.id))
    .filter((user) => {
      if (!keyword) {
        return true;
      }
      return [user.username, user.displayName].some((value) =>
        value.toLowerCase().includes(keyword)
      );
    })
    .map((user) => ({
      id: `role-candidate-${user.id}`,
      memberId: user.id,
      memberName: user.displayName,
      username: user.username,
      type: 'USER'
    }));
  return {
    page: 1,
    records: rows.length,
    rows,
    total: rows.length,
    totalPage: 1
  };
}

const users = [
  {
    id: 'user-1',
    username: 'admin',
    displayName: '系统管理员',
    email: 'admin@brainid.test',
    mobile: '13800000001',
    employeeNumber: 'E0001',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-04 09:12:00',
    modifiedDate: '2026-12-04 09:12:00',
    description: 'Platform administrator'
  },
  {
    id: 'user-2',
    username: 'alice',
    displayName: 'Alice Chen',
    email: 'alice@brainid.test',
    mobile: '13800000002',
    employeeNumber: 'E0002',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-04 08:36:00',
    modifiedDate: '2026-12-03 17:10:00',
    description: 'Frontend engineer'
  },
  {
    id: 'user-3',
    username: 'bob',
    displayName: 'Bob Liu',
    email: 'bob@brainid.test',
    mobile: '13800000003',
    employeeNumber: 'E0003',
    department: '财务部',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-03 15:20:00',
    modifiedDate: '2026-12-02 10:30:00',
    description: 'Finance manager'
  },
  {
    id: 'user-4',
    username: 'carol',
    displayName: 'Carol Wang',
    email: 'carol@brainid.test',
    mobile: '13800000004',
    employeeNumber: 'E0004',
    department: '市场部',
    userType: 'Employee',
    status: 4,
    lastLoginTime: '2026-11-28 10:00:00',
    modifiedDate: '2026-11-28 10:00:00',
    description: 'Marketing specialist'
  },
  {
    id: 'user-5',
    username: 'david',
    displayName: 'David Zhang',
    email: 'david@brainid.test',
    mobile: '13800000005',
    employeeNumber: 'E0005',
    department: '运维部',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-04 07:50:00',
    modifiedDate: '2026-12-01 14:20:00',
    description: 'Operations engineer'
  },
  {
    id: 'user-6',
    username: 'user-06',
    displayName: 'Pagination User 06',
    email: 'user-06@brainid.test',
    mobile: '13800000106',
    employeeNumber: 'E0006',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  },
  {
    id: 'user-7',
    username: 'user-07',
    displayName: 'Pagination User 07',
    email: 'user-07@brainid.test',
    mobile: '13800000107',
    employeeNumber: 'E0007',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  },
  {
    id: 'user-8',
    username: 'user-08',
    displayName: 'Pagination User 08',
    email: 'user-08@brainid.test',
    mobile: '13800000108',
    employeeNumber: 'E0008',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  },
  {
    id: 'user-9',
    username: 'user-09',
    displayName: 'Pagination User 09',
    email: 'user-09@brainid.test',
    mobile: '13800000109',
    employeeNumber: 'E0009',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  },
  {
    id: 'user-10',
    username: 'user-10',
    displayName: 'Pagination User 10',
    email: 'user-10@brainid.test',
    mobile: '13800000110',
    employeeNumber: 'E0010',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  },
  {
    id: 'user-11',
    username: 'user-11',
    displayName: 'Pagination User 11',
    email: 'user-11@brainid.test',
    mobile: '13800000111',
    employeeNumber: 'E0011',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  },
  {
    id: 'user-12',
    username: 'user-12',
    displayName: 'Pagination User 12',
    email: 'user-12@brainid.test',
    mobile: '13800000112',
    employeeNumber: 'E0012',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  },
  {
    id: 'user-13',
    username: 'user-13',
    displayName: 'Pagination User 13',
    email: 'user-13@brainid.test',
    mobile: '13800000113',
    employeeNumber: 'E0013',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  },
  {
    id: 'user-14',
    username: 'user-14',
    displayName: 'Pagination User 14',
    email: 'user-14@brainid.test',
    mobile: '13800000114',
    employeeNumber: 'E0014',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  },
  {
    id: 'user-15',
    username: 'user-15',
    displayName: 'Pagination User 15',
    email: 'user-15@brainid.test',
    mobile: '13800000115',
    employeeNumber: 'E0015',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  },
  {
    id: 'user-16',
    username: 'user-16',
    displayName: 'Pagination User 16',
    email: 'user-16@brainid.test',
    mobile: '13800000116',
    employeeNumber: 'E0016',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  },
  {
    id: 'user-17',
    username: 'user-17',
    displayName: 'Pagination User 17',
    email: 'user-17@brainid.test',
    mobile: '13800000117',
    employeeNumber: 'E0017',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  },
  {
    id: 'user-18',
    username: 'user-18',
    displayName: 'Pagination User 18',
    email: 'user-18@brainid.test',
    mobile: '13800000118',
    employeeNumber: 'E0018',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  },
  {
    id: 'user-19',
    username: 'user-19',
    displayName: 'Pagination User 19',
    email: 'user-19@brainid.test',
    mobile: '13800000119',
    employeeNumber: 'E0019',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  },
  {
    id: 'user-20',
    username: 'user-20',
    displayName: 'Pagination User 20',
    email: 'user-20@brainid.test',
    mobile: '13800000120',
    employeeNumber: 'E0020',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  },
  {
    id: 'user-21',
    username: 'user-21',
    displayName: 'Pagination User 21',
    email: 'user-21@brainid.test',
    mobile: '13800000121',
    employeeNumber: 'E0021',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  },
  {
    id: 'user-22',
    username: 'user-22',
    displayName: 'Pagination User 22',
    email: 'user-22@brainid.test',
    mobile: '13800000122',
    employeeNumber: 'E0022',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  },
  {
    id: 'user-23',
    username: 'user-23',
    displayName: 'Pagination User 23',
    email: 'user-23@brainid.test',
    mobile: '13800000123',
    employeeNumber: 'E0023',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  },
  {
    id: 'user-24',
    username: 'user-24',
    displayName: 'Pagination User 24',
    email: 'user-24@brainid.test',
    mobile: '13800000124',
    employeeNumber: 'E0024',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  },
  {
    id: 'user-25',
    username: 'user-25',
    displayName: 'Pagination User 25',
    email: 'user-25@brainid.test',
    mobile: '13800000125',
    employeeNumber: 'E0025',
    department: '研发中心',
    userType: 'Employee',
    status: 1,
    lastLoginTime: '2026-12-02 10:00:00',
    modifiedDate: '2026-12-02 10:00:00',
    description: 'Generated row for pagination coverage'
  }
];
let userSequence = users.length;

const userOrganizationAssignments = {
  'user-1': 'org-2',
  'user-2': 'org-2',
  'user-3': 'org-3',
  'user-4': 'org-5',
  'user-5': 'org-4'
};
for (const user of users) {
  user.orgId = userOrganizationAssignments[user.id] ?? 'org-2';
}

function userWithOrganization(user) {
  const organization = organizations.find((item) => item.id === user.orgId);
  return organization ? { ...user, depts: [organization] } : user;
}

function userTimestamp() {
  return new Date().toISOString().slice(0, 19).replace('T', ' ');
}

function userPage(searchParams) {
  const pageNumber = Math.max(1, Number(searchParams.get('pageNumber') ?? 1));
  const pageSize = Math.max(1, Number(searchParams.get('pageSize') ?? 20));
  const keyword = (searchParams.get('username') ?? '').trim().toLowerCase();
  const status = searchParams.get('status');
  const orgId = searchParams.get('orgId');
  const tagId = searchParams.get('tagId');
  const taggedUserIds = tagId
    ? new Set(userTagAssignments.filter((item) => item.tagId === tagId).map((item) => item.userId))
    : null;
  const filtered = users
    .filter((user) => {
      if (keyword && !user.username.toLowerCase().includes(keyword)) {
        return false;
      }
      if (status && String(user.status) !== status) {
        return false;
      }
      if (orgId && user.orgId !== orgId) {
        return false;
      }
      return !taggedUserIds || taggedUserIds.has(user.id);
    })
    .sort((left, right) => left.username.localeCompare(right.username));
  const start = (pageNumber - 1) * pageSize;
  return {
    page: pageNumber,
    records: filtered.slice(start, start + pageSize).length,
    rows: filtered.slice(start, start + pageSize).map(userWithOrganization),
    total: filtered.length,
    totalPage: Math.max(1, Math.ceil(filtered.length / pageSize))
  };
}

const groupMembers = [
  {
    id: 'gm-1',
    groupId: 'group-1',
    groupName: '研发团队',
    memberId: 'user-1',
    memberName: '系统管理员',
    type: 'USER',
    username: 'admin',
    displayName: '系统管理员',
    email: 'admin@brainid.test',
    mobile: '13800000001',
    department: '研发中心',
    status: 1,
    createdDate: '2026-12-01 10:00:00'
  },
  {
    id: 'gm-2',
    groupId: 'group-1',
    groupName: '研发团队',
    memberId: 'user-2',
    memberName: 'Alice Chen',
    type: 'USER',
    username: 'alice',
    displayName: 'Alice Chen',
    email: 'alice@brainid.test',
    mobile: '13800000002',
    department: '研发中心',
    status: 1,
    createdDate: '2026-12-01 10:05:00'
  },
  {
    id: 'gm-3',
    groupId: 'group-2',
    groupName: '财务团队',
    memberId: 'user-3',
    memberName: 'Bob Liu',
    type: 'USER',
    username: 'bob',
    displayName: 'Bob Liu',
    email: 'bob@brainid.test',
    mobile: '13800000003',
    department: '财务部',
    status: 1,
    createdDate: '2026-12-02 11:00:00'
  },
  {
    id: 'gm-4',
    groupId: 'group-3',
    groupName: '运维团队',
    memberId: 'user-5',
    memberName: 'David Zhang',
    type: 'USER',
    username: 'david',
    displayName: 'David Zhang',
    email: 'david@brainid.test',
    mobile: '13800000005',
    department: '运维部',
    status: 1,
    createdDate: '2026-12-02 11:20:00'
  }
];
let groupMemberSequence = groupMembers.length;

function groupMemberPage(searchParams) {
  const pageNumber = Math.max(1, Number(searchParams.get('pageNumber') ?? 1));
  const pageSize = Math.max(1, Number(searchParams.get('pageSize') ?? 20));
  const groupId = searchParams.get('groupId');
  const keyword = (searchParams.get('memberName') ?? '').trim().toLowerCase();
  const filtered = groupMembers.filter((member) => {
    if (groupId && member.groupId !== groupId) {
      return false;
    }
    return (
      !keyword ||
      [member.memberName, member.displayName, member.username]
        .filter(Boolean)
        .some((value) => value.toLowerCase().includes(keyword))
    );
  });
  const start = (pageNumber - 1) * pageSize;
  return {
    page: pageNumber,
    records: filtered.slice(start, start + pageSize).length,
    rows: filtered.slice(start, start + pageSize),
    total: filtered.length,
    totalPage: Math.max(1, Math.ceil(filtered.length / pageSize))
  };
}

function groupMemberCandidates(searchParams) {
  const groupId = searchParams.get('groupId');
  const keyword = (searchParams.get('memberName') ?? '').trim().toLowerCase();
  const existing = new Set(
    groupMembers.filter((member) => member.groupId === groupId).map((member) => member.memberId)
  );
  const rows = users
    .filter((user) => !existing.has(user.id))
    .filter((user) => {
      if (!keyword) {
        return true;
      }
      return [user.username, user.displayName].some((value) =>
        value.toLowerCase().includes(keyword)
      );
    })
    .map((user) => ({
      id: `candidate-${user.id}`,
      memberId: user.id,
      memberName: user.displayName,
      displayName: user.displayName,
      username: user.username,
      email: user.email,
      mobile: user.mobile,
      department: user.department,
      type: 'USER',
      status: user.status
    }));
  return {
    page: 1,
    records: rows.length,
    rows,
    total: rows.length,
    totalPage: 1
  };
}

function queryIds(searchParams) {
  const ids = searchParams.getAll('ids');
  if (ids.length === 0) {
    const raw = searchParams.get('ids');
    if (raw) {
      ids.push(...raw.split(','));
    }
  }
  return ids;
}

function dashboard() {
  const now = new Date();
  const month = Array.from({ length: 30 }, (_, index) => {
    const date = new Date(now);
    date.setDate(date.getDate() - 29 + index);
    return {
      reportcount: 60 + ((index * 37) % 90),
      reportstring: date.toISOString().slice(0, 10)
    };
  });
  const dayHour = Array.from({ length: 24 }, (_, index) => ({
    reportcount: 10 + ((index * 13) % 40),
    reportstring: String(index).padStart(2, '0')
  }));
  return {
    instId: 'mock-inst',
    dayCount: 128,
    monthCount: month.reduce((total, point) => total + point.reportcount, 0),
    newUsers: 56,
    onlineUsers: 89,
    activeUsers: 1234,
    totalUsers: 4580,
    totalDepts: 36,
    totalApps: 48,
    totalGroups: 24,
    reportMonth: month,
    reportDayHour: dayHour,
    reportProvince: [
      { reportcount: 860, reportstring: 'Guangdong' },
      { reportcount: 640, reportstring: 'Beijing' },
      { reportcount: 520, reportstring: 'Shanghai' },
      { reportcount: 410, reportstring: 'Zhejiang' },
      { reportcount: 290, reportstring: 'Jiangsu' }
    ],
    reportCountry: [
      { reportcount: 1980, reportstring: 'China' },
      { reportcount: 240, reportstring: 'Singapore' },
      { reportcount: 120, reportstring: 'United States' },
      { reportcount: 60, reportstring: 'Japan' }
    ],
    reportBrowser: [
      { reportcount: 620, reportstring: 'Chrome' },
      { reportcount: 240, reportstring: 'Edge' },
      { reportcount: 180, reportstring: 'Safari' },
      { reportcount: 90, reportstring: 'Firefox' }
    ],
    reportApp: [
      { appname: 'BrainID OAuth', reportcount: 980 },
      { appname: 'Order Center', reportcount: 720 },
      { appname: 'Finance', reportcount: 460 },
      { appname: 'HR Portal', reportcount: 310 },
      { appname: 'Data Platform', reportcount: 180 }
    ]
  };
}

const accessGrants = [
  {
    id: 'access-1',
    appId: 'app-1',
    subjectType: 'ALL',
    subjectId: '*',
    includeDescendants: 0,
    status: 1
  },
  {
    id: 'access-2',
    appId: 'app-2',
    subjectType: 'GROUP',
    subjectId: 'group-1',
    includeDescendants: 0,
    status: 1
  },
  {
    id: 'access-3',
    appId: 'app-3',
    subjectType: 'GROUP',
    subjectId: 'group-1',
    includeDescendants: 0,
    status: 1
  },
  {
    id: 'access-4',
    appId: 'app-1',
    subjectType: 'USER',
    subjectId: 'user-1',
    includeDescendants: 0,
    status: 1
  },
  {
    id: 'access-5',
    appId: 'app-1',
    subjectType: 'ORG',
    subjectId: 'org-1',
    includeDescendants: 1,
    status: 1
  },
  {
    id: 'access-6',
    appId: 'app-3',
    subjectType: 'ORG',
    subjectId: 'org-2',
    includeDescendants: 0,
    status: 1
  }
];
let accessGrantSequence = accessGrants.length;

function isOrgDescendant(orgId, ancestorId) {
  let current = organizations.find((organization) => organization.id === orgId);
  let guard = 0;
  while (current && guard < 20) {
    if (current.id === ancestorId) {
      return true;
    }
    if (!current.parentId) {
      return false;
    }
    current = organizations.find((organization) => organization.id === current.parentId);
    guard += 1;
  }
  return false;
}

function accessMatchesSubject(grant, subjectType, subjectId, includeDescendants) {
  if (subjectType === 'ALL') {
    return grant.subjectType === 'ALL' && grant.subjectId === '*';
  }
  if (subjectType === 'ORG') {
    if (grant.subjectType !== 'ORG') {
      return false;
    }
    if (grant.subjectId === subjectId) {
      return true;
    }
    return (
      Boolean(includeDescendants) &&
      grant.includeDescendants === 1 &&
      isOrgDescendant(subjectId, grant.subjectId)
    );
  }
  return grant.subjectType === subjectType && grant.subjectId === subjectId;
}

function accessGrantView(grant) {
  const app = applications.find((application) => application.id === grant.appId);
  const group =
    grant.subjectType === 'GROUP' ? groups.find((item) => item.id === grant.subjectId) : null;
  return {
    id: grant.id,
    groupId: grant.subjectType === 'GROUP' ? grant.subjectId : null,
    groupName: group?.groupName ?? null,
    appId: app?.id ?? grant.appId,
    appName: app?.appName ?? grant.appId,
    instId: 'mock-inst',
    instName: 'BrainID',
    iconBase64: null,
    subjectType: grant.subjectType,
    subjectId: grant.subjectId,
    includeDescendants: grant.includeDescendants,
    status: grant.status
  };
}

function accessCandidateView(app) {
  return {
    id: app.id,
    groupId: null,
    groupName: null,
    appId: app.id,
    appName: app.appName,
    instId: 'mock-inst',
    instName: 'BrainID',
    iconBase64: null,
    subjectType: null,
    subjectId: null,
    includeDescendants: 0,
    status: app.status
  };
}

function accessPage(rows, searchParams) {
  const pageNumber = Math.max(1, Number(searchParams.get('pageNumber') ?? 1));
  const pageSize = Math.max(1, Number(searchParams.get('pageSize') ?? 20));
  const keyword = (searchParams.get('appName') ?? '').trim().toLowerCase();
  const filtered = rows
    .filter((row) => !keyword || (row.appName ?? '').toLowerCase().includes(keyword))
    .sort((left, right) => (left.appName ?? '').localeCompare(right.appName ?? ''));
  const start = (pageNumber - 1) * pageSize;
  return {
    page: pageNumber,
    records: filtered.length,
    rows: filtered.slice(start, start + pageSize),
    total: filtered.length,
    totalPage: Math.max(1, Math.ceil(filtered.length / pageSize))
  };
}

const loginSessions = [
  {
    id: 'session-1',
    sessionId: 'session-1',
    userId: 'user-1',
    username: 'admin',
    displayName: '系统管理员',
    loginType: 'Local Login',
    provider: '',
    sourceIp: '203.0.113.24',
    country: 'China',
    province: 'Beijing',
    city: 'Beijing',
    location: 'Beijing, China',
    browser: 'Chrome',
    platform: 'macOS',
    application: 'BrainID OAuth',
    loginTime: '2026-12-04 09:12:00',
    logoutTime: null,
    sessionStatus: 1,
    instId: 'mock-inst',
    instName: 'BrainID'
  },
  {
    id: 'session-2',
    sessionId: 'session-2',
    userId: 'user-2',
    username: 'alice',
    displayName: 'Alice Chen',
    loginType: 'Social Sign On',
    provider: 'WeCom',
    sourceIp: '198.51.100.10',
    country: 'China',
    province: 'Shanghai',
    city: 'Shanghai',
    location: 'Shanghai, China',
    browser: 'Safari',
    platform: 'macOS',
    application: 'BrainID OAuth',
    loginTime: '2026-12-04 08:36:00',
    logoutTime: null,
    sessionStatus: 1,
    instId: 'mock-inst',
    instName: 'BrainID'
  },
  {
    id: 'session-3',
    sessionId: 'session-3',
    userId: 'user-3',
    username: 'bob',
    displayName: 'Bob Liu',
    loginType: 'Local Login',
    provider: '',
    sourceIp: '203.0.113.55',
    country: 'China',
    province: 'Guangdong',
    city: 'Shenzhen',
    location: 'Shenzhen · Guangdong · China',
    browser: 'Edge',
    platform: 'Windows',
    application: 'Order Center',
    loginTime: '2026-12-03 15:20:00',
    logoutTime: null,
    sessionStatus: 1,
    instId: 'mock-inst',
    instName: 'BrainID'
  },
  {
    id: 'session-4',
    sessionId: 'session-4',
    userId: 'user-5',
    username: 'david',
    displayName: 'David Zhang',
    loginType: 'Congress',
    provider: '',
    sourceIp: '192.0.2.8',
    country: 'China',
    province: 'Zhejiang',
    city: 'Hangzhou',
    location: 'Hangzhou · Zhejiang · China',
    browser: 'Chrome',
    platform: 'Windows',
    application: 'BrainID MGPT',
    loginTime: '2026-12-04 07:50:00',
    logoutTime: null,
    sessionStatus: 1,
    instId: 'mock-inst',
    instName: 'BrainID'
  },
  {
    id: 'session-5',
    sessionId: 'session-5',
    userId: 'user-4',
    username: 'carol',
    displayName: 'Carol Wang',
    loginType: 'RemeberMe',
    provider: '',
    sourceIp: '198.51.100.77',
    country: 'China',
    province: 'Sichuan',
    city: 'Chengdu',
    location: 'Chengdu · Sichuan · China',
    browser: 'Firefox',
    platform: 'Linux',
    application: 'BrainID OAuth',
    loginTime: '2026-12-02 10:00:00',
    logoutTime: null,
    sessionStatus: 1,
    instId: 'mock-inst',
    instName: 'BrainID'
  },
  {
    id: 'session-6',
    sessionId: 'session-6',
    userId: 'user-1',
    username: 'admin',
    displayName: '系统管理员',
    loginType: 'Congress',
    provider: '',
    sourceIp: '203.0.113.24',
    country: 'China',
    province: 'Beijing',
    city: 'Beijing',
    location: 'Beijing, China',
    browser: 'Chrome',
    platform: 'macOS',
    application: 'BrainID MGPT',
    loginTime: '2026-12-04 09:10:00',
    logoutTime: null,
    sessionStatus: 1,
    instId: 'mock-inst',
    instName: 'BrainID'
  },
  {
    id: 'session-7',
    sessionId: 'session-7',
    userId: 'user-2',
    username: 'alice',
    displayName: 'Alice Chen',
    loginType: 'Local Login',
    provider: '',
    sourceIp: '198.51.100.12',
    country: 'China',
    province: 'Shanghai',
    city: 'Shanghai',
    location: 'Shanghai, China',
    browser: 'WeCom',
    platform: 'iOS',
    application: 'BrainID OAuth',
    loginTime: '2026-12-03 18:05:00',
    logoutTime: null,
    sessionStatus: 1,
    instId: 'mock-inst',
    instName: 'BrainID'
  }
];

function sessionPage(searchParams) {
  const pageNumber = Math.max(1, Number(searchParams.get('pageNumber') ?? 1));
  const pageSize = Math.max(1, Number(searchParams.get('pageSize') ?? 20));
  const username = (searchParams.get('username') ?? '').trim().toLowerCase();
  const loginType = searchParams.get('loginType');
  const filtered = loginSessions
    .filter((session) => !username || session.username.toLowerCase().includes(username))
    .filter((session) => !loginType || session.loginType === loginType)
    .sort((left, right) => right.loginTime.localeCompare(left.loginTime));
  const start = (pageNumber - 1) * pageSize;
  return {
    page: pageNumber,
    records: filtered.length,
    rows: filtered.slice(start, start + pageSize),
    total: filtered.length,
    totalPage: Math.max(1, Math.ceil(filtered.length / pageSize))
  };
}

const synchronizers = [
  {
    id: 'sync-1',
    name: 'LDAP 研发目录同步',
    sourceType: 'LDAP',
    service: 'ldapSynchronizerService',
    scheduler: '0 0 2 * * ?',
    status: '1',
    providerUrl: 'ldap://ldap.brainid.test:389',
    driverClass: '',
    principal: 'cn=admin,dc=brainid,dc=test',
    credentials: 'mock-ldap-secret',
    msadDomain: '',
    sslSwitch: '0',
    trustStore: '',
    trustStorePassword: '',
    userBasedn: 'ou=users,dc=brainid,dc=test',
    userFilters: '(objectClass=person)',
    orgBasedn: 'ou=groups,dc=brainid,dc=test',
    orgFilters: '(objectClass=groupOfNames)',
    description: '同步研发目录中的用户与组织',
    createdBy: 'admin',
    modifiedBy: 'admin',
    createdDate: '2026-11-20 10:00:00',
    modifiedDate: '2026-12-04 09:10:00',
    instId: 'mock-inst',
    instName: 'BrainID'
  },
  {
    id: 'sync-2',
    name: '企业微信通讯录同步',
    sourceType: 'WORKWEIXIN',
    service: 'workweixinSynchronizerService',
    scheduler: '0 30 3 * * ?',
    status: '1',
    providerUrl: 'https://qyapi.weixin.qq.com',
    driverClass: '',
    principal: 'ww-agent-100001',
    credentials: 'mock-workweixin-secret',
    msadDomain: '',
    sslSwitch: '1',
    trustStore: '',
    trustStorePassword: '',
    userBasedn: '',
    userFilters: '',
    orgBasedn: '',
    orgFilters: '',
    description: '每天同步企业微信部门与成员',
    createdBy: 'admin',
    modifiedBy: 'admin',
    createdDate: '2026-11-22 14:00:00',
    modifiedDate: '2026-12-03 18:45:00',
    instId: 'mock-inst',
    instName: 'BrainID'
  },
  {
    id: 'sync-3',
    name: 'AD 域账号同步',
    sourceType: 'MSAD',
    service: 'activeDirectorySynchronizerService',
    scheduler: '0 0 4 * * ?',
    status: '0',
    providerUrl: 'ldaps://dc01.brainid.test:636',
    driverClass: '',
    principal: 'CN=svc-sync,OU=Service,DC=brainid,DC=test',
    credentials: 'mock-ad-secret',
    msadDomain: 'brainid.test',
    sslSwitch: '1',
    trustStore: '/etc/brainid/truststore.jks',
    trustStorePassword: 'mock-truststore-secret',
    userBasedn: 'OU=Users,DC=brainid,DC=test',
    userFilters: '(&(objectClass=user)(objectCategory=person))',
    orgBasedn: 'OU=Groups,DC=brainid,DC=test',
    orgFilters: '(objectClass=group)',
    description: '域控账号与安全组同步，当前已停用',
    createdBy: 'admin',
    modifiedBy: 'admin',
    createdDate: '2026-11-25 09:20:00',
    modifiedDate: '2026-12-02 11:05:00',
    instId: 'mock-inst',
    instName: 'BrainID'
  }
];
let synchronizerSequence = synchronizers.length;

function synchronizerTimestamp() {
  return new Date().toISOString().slice(0, 19).replace('T', ' ');
}

function synchronizerPage(searchParams) {
  const pageNumber = Math.max(1, Number(searchParams.get('pageNumber') ?? 1));
  const pageSize = Math.max(1, Number(searchParams.get('pageSize') ?? 20));
  const keyword = (searchParams.get('name') ?? '').trim().toLowerCase();
  const sourceType = searchParams.get('sourceType');
  const status = searchParams.get('status');
  const filtered = synchronizers
    .filter((synchronizer) => !keyword || synchronizer.name.toLowerCase().includes(keyword))
    .filter((synchronizer) => !sourceType || synchronizer.sourceType === sourceType)
    .filter((synchronizer) => !status || synchronizer.status === status)
    .sort((left, right) => right.modifiedDate.localeCompare(left.modifiedDate));
  const start = (pageNumber - 1) * pageSize;
  return {
    page: pageNumber,
    records: filtered.slice(start, start + pageSize).length,
    rows: filtered.slice(start, start + pageSize),
    total: filtered.length,
    totalPage: Math.max(1, Math.ceil(filtered.length / pageSize))
  };
}

const connectors = [
  {
    id: 'conn-1',
    connName: 'HR 系统连接器',
    providerUrl: 'https://hr.brainid.test/api',
    principal: 'brainid-sync',
    credentials: 'mock-hr-secret',
    filters: 'status=ACTIVE',
    scheduler: '0 0 1 * * ?',
    justInTime: 1,
    status: '1',
    description: 'HR 入转调离事件来源',
    createdBy: 'admin',
    modifiedBy: 'admin',
    createdDate: '2026-11-18 09:30:00',
    modifiedDate: '2026-12-03 16:20:00',
    instId: 'mock-inst',
    instName: 'BrainID'
  },
  {
    id: 'conn-2',
    connName: 'LDAP 账号连接器',
    providerUrl: 'ldap://ldap.brainid.test:389',
    principal: 'cn=admin,dc=brainid,dc=test',
    credentials: 'mock-conn-ldap-secret',
    filters: '(objectClass=person)',
    scheduler: '',
    justInTime: 0,
    status: '1',
    description: 'LDAP 账号查询与校验',
    createdBy: 'admin',
    modifiedBy: 'admin',
    createdDate: '2026-11-19 15:40:00',
    modifiedDate: '2026-12-01 10:15:00',
    instId: 'mock-inst',
    instName: 'BrainID'
  },
  {
    id: 'conn-3',
    connName: '旧版 OA 连接器',
    providerUrl: 'https://oa-legacy.brainid.test/api',
    principal: 'oa-bridge',
    credentials: 'mock-oa-secret',
    filters: '',
    scheduler: '0 0 5 * * ?',
    justInTime: 0,
    status: '0',
    description: '历史 OA 系统对接，已停用',
    createdBy: 'admin',
    modifiedBy: 'admin',
    createdDate: '2026-11-10 08:50:00',
    modifiedDate: '2026-11-28 17:30:00',
    instId: 'mock-inst',
    instName: 'BrainID'
  }
];
let connectorSequence = connectors.length;

function connectorTimestamp() {
  return new Date().toISOString().slice(0, 19).replace('T', ' ');
}

function connectorPage(searchParams) {
  const pageNumber = Math.max(1, Number(searchParams.get('pageNumber') ?? 1));
  const pageSize = Math.max(1, Number(searchParams.get('pageSize') ?? 20));
  const keyword = (searchParams.get('connName') ?? '').trim().toLowerCase();
  const status = searchParams.get('status');
  const filtered = connectors
    .filter((connector) => !keyword || connector.connName.toLowerCase().includes(keyword))
    .filter((connector) => !status || connector.status === status)
    .sort((left, right) => right.modifiedDate.localeCompare(left.modifiedDate));
  const start = (pageNumber - 1) * pageSize;
  return {
    page: pageNumber,
    records: filtered.slice(start, start + pageSize).length,
    rows: filtered.slice(start, start + pageSize),
    total: filtered.length,
    totalPage: Math.max(1, Math.ceil(filtered.length / pageSize))
  };
}

const socialProviders = [
  {
    id: 'social-1',
    provider: 'wecom',
    providerName: '企业微信',
    icon: '',
    clientId: 'ww-client-100001',
    clientSecret: 'mock-wecom-secret',
    agentId: '100001',
    display: 'true',
    sortIndex: 1,
    scanCode: 'true',
    status: 1,
    instId: 'mock-inst',
    instName: 'BrainID',
    redirectUri: 'http://localhost:4200/passport/callback/wecom',
    createdBy: 'admin',
    modifiedBy: 'admin',
    createdDate: '2026-11-20 10:00:00',
    modifiedDate: '2026-12-04 09:40:00'
  },
  {
    id: 'social-2',
    provider: 'feishu',
    providerName: '飞书',
    icon: '',
    clientId: 'cli_a1b2c3d4',
    clientSecret: 'mock-feishu-secret',
    agentId: '',
    display: 'true',
    sortIndex: 2,
    scanCode: 'false',
    status: 1,
    instId: 'mock-inst',
    instName: 'BrainID',
    redirectUri: 'http://localhost:4200/passport/callback/feishu',
    createdBy: 'admin',
    modifiedBy: 'admin',
    createdDate: '2026-11-22 14:30:00',
    modifiedDate: '2026-12-03 16:05:00'
  },
  {
    id: 'social-3',
    provider: 'dingtalk',
    providerName: '钉钉',
    icon: '',
    clientId: 'ding-app-key',
    clientSecret: 'mock-dingtalk-secret',
    agentId: '',
    display: 'false',
    sortIndex: 3,
    scanCode: 'false',
    status: 0,
    instId: 'mock-inst',
    instName: 'BrainID',
    redirectUri: 'http://localhost:4200/passport/callback/dingtalk',
    createdBy: 'admin',
    modifiedBy: 'admin',
    createdDate: '2026-11-25 09:10:00',
    modifiedDate: '2026-11-30 14:20:00'
  }
];
let socialProviderSequence = socialProviders.length;

function socialProviderTimestamp() {
  return new Date().toISOString().slice(0, 19).replace('T', ' ');
}

function socialProviderPage(searchParams) {
  const pageNumber = Math.max(1, Number(searchParams.get('pageNumber') ?? 1));
  const pageSize = Math.max(1, Number(searchParams.get('pageSize') ?? 20));
  const keyword = (searchParams.get('providerName') ?? '').trim().toLowerCase();
  const providerValue = searchParams.get('provider');
  const status = searchParams.get('status');
  const filtered = socialProviders
    .filter((provider) => !keyword || provider.providerName.toLowerCase().includes(keyword))
    .filter((provider) => !providerValue || provider.provider === providerValue)
    .filter((provider) => !status || String(provider.status) === status)
    .sort((left, right) => left.sortIndex - right.sortIndex);
  const start = (pageNumber - 1) * pageSize;
  return {
    page: pageNumber,
    records: filtered.slice(start, start + pageSize).length,
    rows: filtered.slice(start, start + pageSize),
    total: filtered.length,
    totalPage: Math.max(1, Math.ceil(filtered.length / pageSize))
  };
}

let ldapContext = {
  id: 'mock-inst',
  product: 'StandardLDAP',
  providerUrl: 'ldap://ldap.brainid.test:389',
  principal: 'cn=admin,dc=brainid,dc=test',
  credentials: 'mock-ldap-secret',
  filters: 'uid',
  basedn: 'ou=people,dc=brainid,dc=test',
  msadDomain: '',
  accountMapping: 'YES',
  sslSwitch: 'NO',
  trustStore: '',
  trustStorePassword: '',
  description: '用于内网账号的 LDAP 认证',
  status: 1,
  createdBy: 'admin',
  modifiedBy: 'admin',
  createdDate: '2026-11-21 09:30:00',
  modifiedDate: '2026-12-03 15:10:00',
  instId: 'mock-inst',
  instName: 'BrainID'
};

let emailSenderConfig = {
  id: 'mock-inst',
  account: 'no-reply@brainid.test',
  credentials: 'mock-email-secret',
  smtpHost: 'smtp.brainid.test',
  port: 465,
  sslSwitch: 1,
  sender: 'BrainID 身份平台',
  encoding: 'utf-8',
  protocol: 'smtp',
  status: 1,
  instId: 'mock-inst',
  instName: 'BrainID',
  description: '统一登录验证码与通知邮件',
  createdBy: 'admin',
  modifiedBy: 'admin',
  createdDate: '2026-11-21 09:30:00',
  modifiedDate: '2026-12-03 15:10:00'
};

let smsProviderConfig = {
  id: 'mock-inst',
  provider: 'aliyun',
  providerName: '阿里云短信',
  message: '',
  appKey: 'LTAI5tMockKey',
  appSecret: 'mock-sms-secret',
  templateId: 'SMS_2026001',
  signName: 'BrainID',
  smsSdkAppId: '',
  description: '登录验证码短信',
  status: 1,
  instId: 'mock-inst',
  instName: 'BrainID',
  createdBy: 'admin',
  modifiedBy: 'admin',
  createdDate: '2026-11-21 10:20:00',
  modifiedDate: '2026-12-02 17:45:00'
};

let passwordPolicyConfig = {
  id: 'policy-1',
  minLength: 8,
  maxLength: 32,
  lowerCase: 1,
  upperCase: 1,
  digits: 1,
  specialChar: 1,
  attempts: 5,
  duration: 30,
  expiration: 90,
  username: 1,
  history: 3,
  dictionary: 1,
  alphabetical: 1,
  numerical: 1,
  qwerty: 1,
  occurances: 3,
  randomPasswordLength: 20
};

const loginHistories = [
  {
    id: 'login-h1',
    sessionId: 'sess-h1',
    userId: 'user-1',
    username: 'admin',
    displayName: '系统管理员',
    loginType: 'Local Login',
    message: 'success',
    code: '',
    provider: '',
    sourceIp: '198.51.100.8',
    country: 'China',
    province: 'Shanghai',
    city: 'Shanghai',
    location: 'Shanghai, China',
    browser: 'Chrome',
    platform: 'macOS',
    application: 'BrainID OAuth',
    loginTime: '2026-12-04 09:12:00',
    logoutTime: null
  },
  {
    id: 'login-h2',
    sessionId: 'sess-h2',
    userId: 'user-2',
    username: 'alice',
    displayName: 'Alice Chen',
    loginType: 'Local Login',
    message: 'success',
    code: '',
    provider: '',
    sourceIp: '203.0.113.24',
    country: 'China',
    province: 'Shanghai',
    city: 'Shanghai',
    location: 'Shanghai, China',
    browser: 'Chrome',
    platform: 'macOS',
    application: 'BrainID OAuth',
    loginTime: '2026-12-04 08:36:00',
    logoutTime: null
  },
  {
    id: 'login-h3',
    sessionId: 'sess-h3',
    userId: 'user-3',
    username: 'bob',
    displayName: 'Bob Liu',
    loginType: 'Social Sign On',
    message: 'success',
    code: '',
    provider: 'wecom',
    sourceIp: '203.0.113.51',
    country: 'China',
    province: 'Beijing',
    city: 'Beijing',
    location: 'Beijing, China',
    browser: 'WeCom',
    platform: 'iOS',
    application: 'BrainID OAuth',
    loginTime: '2026-12-03 15:20:00',
    logoutTime: '2026-12-03 18:02:00'
  },
  {
    id: 'login-h4',
    sessionId: 'sess-h4',
    userId: 'user-4',
    username: 'carol',
    displayName: 'Carol Wang',
    loginType: 'Local Login',
    message: 'password error',
    code: 'AUTH_FAILED',
    provider: '',
    sourceIp: '198.51.100.77',
    country: 'China',
    province: 'Guangdong',
    city: 'Shenzhen',
    location: 'Shenzhen, China',
    browser: 'Safari',
    platform: 'macOS',
    application: 'BrainID OAuth',
    loginTime: '2026-12-03 11:05:00',
    logoutTime: null
  },
  {
    id: 'login-h5',
    sessionId: 'sess-h5',
    userId: 'user-5',
    username: 'david',
    displayName: 'David Zhang',
    loginType: 'Jwt',
    message: 'success',
    code: '',
    provider: '',
    sourceIp: '192.0.2.19',
    country: 'China',
    province: 'Zhejiang',
    city: 'Hangzhou',
    location: 'Hangzhou, China',
    browser: 'Edge',
    platform: 'Windows',
    application: 'Order Center',
    loginTime: '2026-12-02 09:45:00',
    logoutTime: null
  },
  {
    id: 'login-h6',
    sessionId: 'sess-h6',
    userId: 'user-x',
    username: 'eve',
    displayName: 'Eve',
    loginType: 'Local Login',
    message: 'user not exist',
    code: 'USER_NOT_FOUND',
    provider: '',
    sourceIp: '198.51.100.200',
    country: 'China',
    province: 'Shanghai',
    city: 'Shanghai',
    location: 'Shanghai, China',
    browser: 'Firefox',
    platform: 'Linux',
    application: 'BrainID OAuth',
    loginTime: '2026-12-01 22:14:00',
    logoutTime: null
  }
];

const loginAppsHistories = [
  {
    id: 'access-h1',
    sessionId: 'sess-h1',
    appId: 'app-1',
    appName: 'BrainID OAuth',
    userId: 'user-1',
    username: 'admin',
    displayName: '系统管理员',
    loginTime: '2026-12-04 09:12:30'
  },
  {
    id: 'access-h2',
    sessionId: 'sess-h2',
    appId: 'app-2',
    appName: 'Order Center',
    userId: 'user-2',
    username: 'alice',
    displayName: 'Alice Chen',
    loginTime: '2026-12-04 09:02:10'
  },
  {
    id: 'access-h3',
    sessionId: 'sess-h2',
    appId: 'app-1',
    appName: 'BrainID OAuth',
    userId: 'user-2',
    username: 'alice',
    displayName: 'Alice Chen',
    loginTime: '2026-12-04 08:37:00'
  },
  {
    id: 'access-h4',
    sessionId: 'sess-h3',
    appId: 'app-3',
    appName: 'Finance Portal',
    userId: 'user-3',
    username: 'bob',
    displayName: 'Bob Liu',
    loginTime: '2026-12-03 15:22:40'
  },
  {
    id: 'access-h5',
    sessionId: 'sess-h5',
    appId: 'app-4',
    appName: 'HR Portal',
    userId: 'user-5',
    username: 'david',
    displayName: 'David Zhang',
    loginTime: '2026-12-02 09:47:15'
  }
];

const synchronizerHistories = [
  {
    id: 'sync-h1',
    syncId: 'sync-1',
    sessionId: 'sync-run-1',
    syncName: 'LDAP 研发目录同步',
    objectId: 'user-2',
    objectType: 'USER',
    objectName: 'Alice Chen',
    syncTime: '2026-12-04 02:00:12',
    result: 'success'
  },
  {
    id: 'sync-h2',
    syncId: 'sync-1',
    sessionId: 'sync-run-1',
    syncName: 'LDAP 研发目录同步',
    objectId: 'org-2',
    objectType: 'ORG',
    objectName: '研发中心',
    syncTime: '2026-12-04 02:00:08',
    result: 'success'
  },
  {
    id: 'sync-h3',
    syncId: 'sync-2',
    sessionId: 'sync-run-2',
    syncName: '企业微信通讯录同步',
    objectId: 'org-9',
    objectType: 'ORG',
    objectName: '企业微信/市场部',
    syncTime: '2026-12-03 03:30:04',
    result: 'fail'
  },
  {
    id: 'sync-h4',
    syncId: 'sync-2',
    sessionId: 'sync-run-2',
    syncName: '企业微信通讯录同步',
    objectId: 'user-4',
    objectType: 'USER',
    objectName: 'Carol Wang',
    syncTime: '2026-12-03 03:30:01',
    result: 'success'
  },
  {
    id: 'sync-h5',
    syncId: 'sync-1',
    sessionId: 'sync-run-3',
    syncName: 'LDAP 研发目录同步',
    objectId: 'user-5',
    objectType: 'USER',
    objectName: 'David Zhang',
    syncTime: '2026-12-02 02:00:10',
    result: 'success'
  },
  {
    id: 'sync-h6',
    syncId: 'sync-3',
    sessionId: 'sync-run-4',
    syncName: 'AD 域账号同步',
    objectId: 'cn=svc-sync',
    objectType: 'USER',
    objectName: 'svc-sync',
    syncTime: '2026-12-01 04:00:03',
    result: 'fail'
  }
];

const connectorHistories = [
  {
    id: 'conn-h1',
    conName: 'HR 系统连接器',
    topic: 'PROVISIONING',
    actionType: 'CREATE',
    sourceId: 'conn-1',
    sourceName: 'HR 系统',
    objectId: 'user-5',
    objectName: 'david',
    description: 'HR 入转调离事件触发即时开户',
    syncTime: '2026-12-04 01:00:20',
    result: 'success'
  },
  {
    id: 'conn-h2',
    conName: 'HR 系统连接器',
    topic: 'PROVISIONING',
    actionType: 'UPDATE',
    sourceId: 'conn-1',
    sourceName: 'HR 系统',
    objectId: 'user-3',
    objectName: 'bob',
    description: '岗位调整同步至目标系统',
    syncTime: '2026-12-03 01:00:12',
    result: 'success'
  },
  {
    id: 'conn-h3',
    conName: 'LDAP 账号连接器',
    topic: 'ACCOUNT',
    actionType: 'QUERY',
    sourceId: 'conn-2',
    sourceName: 'LDAP',
    objectId: 'user-2',
    objectName: 'alice',
    description: '登录前账号存在性校验',
    syncTime: '2026-12-02 18:22:45',
    result: 'success'
  },
  {
    id: 'conn-h4',
    conName: 'LDAP 账号连接器',
    topic: 'ACCOUNT',
    actionType: 'QUERY',
    sourceId: 'conn-2',
    sourceName: 'LDAP',
    objectId: 'user-x',
    objectName: 'eve',
    description: '账号不存在，拒绝登录',
    syncTime: '2026-12-01 22:14:02',
    result: 'fail'
  },
  {
    id: 'conn-h5',
    conName: '旧版 OA 连接器',
    topic: 'PROVISIONING',
    actionType: 'DISABLE',
    sourceId: 'conn-3',
    sourceName: 'OA 系统',
    objectId: 'user-4',
    objectName: 'carol',
    description: '离职流程关闭 OA 账号',
    syncTime: '2026-11-28 10:05:30',
    result: 'success'
  }
];

const systemLogs = [
  {
    id: 'sys-h1',
    topic: 'USER',
    message: 'Alice Chen[alice]',
    messageAction: 'UPDATE',
    messageResult: 'SUCCESS',
    userId: 'user-1',
    username: 'admin',
    displayName: '系统管理员',
    executeTime: '2026-12-04 09:20:33',
    jsonCotent: JSON.stringify({ username: 'alice', status: 1, department: '研发中心' })
  },
  {
    id: 'sys-h2',
    topic: 'ORGANIZATION',
    message: '研发中心[RND]',
    messageAction: 'CREATE',
    messageResult: 'SUCCESS',
    userId: 'user-1',
    username: 'admin',
    displayName: '系统管理员',
    executeTime: '2026-12-04 09:05:18',
    jsonCotent: JSON.stringify({ orgCode: 'RND', orgName: '研发中心', parentId: 'org-1' })
  },
  {
    id: 'sys-h3',
    topic: 'ROLE',
    message: '审计员[AUDITOR]',
    messageAction: 'DELETE',
    messageResult: 'SUCCESS',
    userId: 'user-1',
    username: 'admin',
    displayName: '系统管理员',
    executeTime: '2026-12-03 17:42:06',
    jsonCotent: JSON.stringify({ id: 'ROLE_AUDITOR', roleName: '审计员' })
  },
  {
    id: 'sys-h4',
    topic: 'APPLICATION',
    message: 'Order Center[app-2]',
    messageAction: 'UPDATE',
    messageResult: 'FAIL',
    userId: 'user-1',
    username: 'admin',
    displayName: '系统管理员',
    executeTime: '2026-12-03 16:10:54',
    jsonCotent: JSON.stringify({ appName: 'Order Center', visible: 0 })
  },
  {
    id: 'sys-h5',
    topic: 'SYNCHRONIZER',
    message: 'LDAP 研发目录同步[sync-1]',
    messageAction: 'UPDATE',
    messageResult: 'SUCCESS',
    userId: 'user-1',
    username: 'admin',
    displayName: '系统管理员',
    executeTime: '2026-12-03 15:30:27',
    jsonCotent: JSON.stringify({ id: 'sync-1', scheduler: '0 0 2 * * ?' })
  },
  {
    id: 'sys-h6',
    topic: 'GROUP',
    message: '研发团队[RND_TEAM]',
    messageAction: 'CREATE',
    messageResult: 'SUCCESS',
    userId: 'user-1',
    username: 'admin',
    displayName: '系统管理员',
    executeTime: '2026-12-02 11:26:41',
    jsonCotent: JSON.stringify({ groupCode: 'RND_TEAM', groupName: '研发团队' })
  }
];

function withinDateRange(value, startDate, endDate) {
  if (!value) {
    return true;
  }
  if (startDate && value < startDate) {
    return false;
  }
  if (endDate && value > endDate) {
    return false;
  }
  return true;
}

function historyPage(rows, searchParams, options) {
  const pageNumber = Math.max(1, Number(searchParams.get('pageNumber') ?? 1));
  const pageSize = Math.max(1, Number(searchParams.get('pageSize') ?? 20));
  const startDate = searchParams.get('startDate') ?? '';
  const endDate = searchParams.get('endDate') ?? '';
  const result = searchParams.get('result') ?? '';
  const keyword = (searchParams.get(options.keywordKey) ?? '').trim().toLowerCase();
  const filtered = rows
    .filter((row) => {
      const field = String(row[options.keywordField] ?? '').toLowerCase();
      if (keyword) {
        if (options.exact ? field !== keyword : !field.includes(keyword)) {
          return false;
        }
      }
      if (result && String(row.result ?? '') !== result) {
        return false;
      }
      if (
        options.dateField &&
        !withinDateRange(String(row[options.dateField] ?? ''), startDate, endDate)
      ) {
        return false;
      }
      return true;
    })
    .sort((left, right) =>
      String(right[options.dateField ?? 'id'] ?? '').localeCompare(
        String(left[options.dateField ?? 'id'] ?? '')
      )
    );
  const start = (pageNumber - 1) * pageSize;
  return {
    page: pageNumber,
    records: filtered.slice(start, start + pageSize).length,
    rows: filtered.slice(start, start + pageSize),
    total: filtered.length,
    totalPage: Math.max(1, Math.ceil(filtered.length / pageSize))
  };
}

const institution = {
  id: 'mock-inst',
  name: 'BrainID',
  fullName: 'BrainID 统一身份平台',
  division: '平台研发部',
  country: 'China',
  region: 'Shanghai',
  locality: 'Shanghai',
  street: 'Pudong Software Park, Building 6',
  address: '上海市浦东新区软件园 6 号楼',
  contact: '王小明',
  postalCode: '200000',
  phone: '+86 21 5555 0000',
  fax: '',
  email: 'contact@brainid.test',
  description: 'BrainID 统一身份与访问管理平台',
  logo: '',
  domain: 'oauth.brainid.test',
  frontTitle: 'BrainID 统一身份平台',
  consoleDomain: 'mgpt.brainid.test',
  consoleTitle: 'BrainID MGPT',
  defaultUri: 'https://oauth.brainid.test'
};

const server = http.createServer(async (request, response) => {
  const url = new URL(request.url ?? '/', `http://localhost:${port}`);
  const path = url.pathname;
  const send = (body, status = 200, headers = {}) => {
    response.writeHead(status, {
      'content-type': 'application/json; charset=utf-8',
      'cache-control': 'no-store',
      ...headers
    });
    response.end(body);
  };
  const sendToken = (tokenBody, status = 200) => {
    return send(envelope(tokenBody), status, {
      'set-cookie': refreshCookie(tokenBody.refresh_token ?? 'mock-refresh-token')
    });
  };

  let body = '';
  for await (const chunk of request) {
    body += chunk;
  }
  let payload;
  try {
    payload = body ? JSON.parse(body) : {};
  } catch {
    payload = {};
  }

  if (path.endsWith('/sign/login/get')) {
    return send(
      envelope({
        state: 'mock-state',
        captcha: 'NONE',
        inst: { id: 'mock-inst', name: 'BrainID', fullName: 'BrainID 身份平台' },
        mfaEnabled: true,
        phoneLoginEnabled: true,
        qrEnabled: true,
        socialProviders: ['wecom', 'feishu', 'dingtalk']
      })
    );
  }
  if (path.endsWith('/sign/auth/token/refresh')) {
    const bodyToken = typeof payload.refreshToken === 'string' ? payload.refreshToken.trim() : '';
    const refreshToken = bodyToken || readCookie(request, REFRESH_COOKIE);
    if (!refreshToken || refreshToken === 'broken-refresh-token') {
      return send(failure('Invalid refresh token'), 401, {
        'set-cookie': refreshCookie('', 0)
      });
    }
    return sendToken(token({ token: 'mock-access-token' }));
  }
  if (path.endsWith('/sign/login/remember')) {
    if (!state.remembered) {
      return send(envelope(null));
    }
    return sendToken(token({ remeberMe: 'true', authorities: state.authorities }));
  }
  if (path.endsWith('/sign/logon/qrcode/status')) {
    return send(envelope({ status: 'PENDING' }));
  }
  if (path.endsWith('/sign/logon/qrcode') && request.method === 'POST') {
    return send(
      envelope({
        ticket: 'mock-qr-ticket',
        pollToken: 'mock-poll-token',
        scanUrl: `${appOrigin}/passport/callback/wecom?code=qr&state=mock`
      })
    );
  }
  if (path.endsWith('/sign/login/signin')) {
    if (payload.password === 'wrong') {
      return send(failure('Invalid username or password'));
    }
    state.authorities = authoritiesFor(payload.username);
    if (String(payload.remeberMe) === 'true') {
      state.remembered = true;
    }
    return sendToken(
      payload.password === 'mfa'
        ? token({ twoFactor: 1, token: 'pending-token', authorities: state.authorities })
        : token({ authorities: state.authorities })
    );
  }
  if (path.endsWith('/sign/login/mfa')) {
    return sendToken(token({ authorities: state.authorities }));
  }
  if (
    path.endsWith('/sign/login/otp/mobile') ||
    path.endsWith('/sign/login/password/send') ||
    path.endsWith('/sign/login/password/reset')
  ) {
    return send(envelope(null));
  }
  if (path.endsWith('/sign/login/trust')) {
    return url.searchParams.get('ticket') === 'bad'
      ? send(failure('Invalid ticket'))
      : sendToken(token());
  }
  if (path.endsWith('/sign/login/congress')) {
    const audience = (url.searchParams.get('audience') ?? 'MANAGEMENT').toUpperCase();
    if (audience === 'MANAGEMENT' && !isAdministrator()) {
      return send(
        JSON.stringify({
          type: 'about:blank',
          title: 'Forbidden',
          status: 403,
          detail: 'Administrator role required',
          code: 'FORBIDDEN'
        }),
        403
      );
    }
    return send(envelope(`${audience.toLowerCase()}:mock-congress`));
  }
  if (path.endsWith('/captcha')) {
    return send(envelope({ state: 'mock-state', image: '' }));
  }
  if (path.endsWith('/logout')) {
    return send(envelope(null));
  }
  if (path.endsWith('/uc/profile')) {
    const profile = {
      username: 'demo',
      displayName: '演示账号',
      nickName: '',
      givenName: '',
      familyName: '',
      webSite: '',
      locale: 'zh-CN',
      timeZone: 'Asia/Shanghai',
      preferredLanguage: 'zh-CN',
      email: 'demo@example.com',
      emailVerified: true,
      mobile: '',
      mobileVerified: false,
      smsAvailable: true,
      picture: null
    };
    return send(JSON.stringify(request.method === 'PUT' ? { ...profile, ...payload } : profile));
  }
  if (path.endsWith('/uc/tokens') && request.method === 'GET') {
    return send(JSON.stringify({ items: [], page: 0, size: 50, total: 0 }));
  }
  if (path.endsWith('/uc/devices') && request.method === 'GET') {
    return send(JSON.stringify({ page: 1, size: 50, total: 0, rows: [] }));
  }
  if (path.endsWith('/uc/devices/revoke-all') && request.method === 'POST') {
    return send(JSON.stringify({ revoked: 0 }));
  }
  if (path.endsWith('/uc/password') && request.method === 'POST') {
    return send('null');
  }
  if (path.endsWith('/uc/mfa')) {
    return send(
      JSON.stringify({
        totpEnabled: false,
        digits: 6,
        period: 30,
        issuer: 'BrainID',
        recoveryRemaining: 0,
        supported: ['TOTP', 'RECOVERY']
      })
    );
  }
  if (path.endsWith('/uc/mfa/recovery-codes') && request.method === 'GET') {
    return send(JSON.stringify({ remaining: 0 }));
  }
  if (path.endsWith('/uc/mfa/recovery-codes') && request.method === 'POST') {
    return send(JSON.stringify({ codes: ['AAAA-1111', 'BBBB-2222'] }));
  }
  if (path.endsWith('/uc/mfa/recovery-codes') && request.method === 'DELETE') {
    response.writeHead(204);
    response.end();
    return;
  }
  if (path.endsWith('/uc/mfa/totp/generate')) {
    return send(
      JSON.stringify({
        secret: 'MOCKSECRET',
        otpauthUri: 'otpauth://totp/BrainID:demo?secret=MOCKSECRET&issuer=BrainID'
      })
    );
  }
  if (path.endsWith('/uc/mfa/totp/bind')) {
    return send('null');
  }
  if (path.endsWith('/uc/mfa/totp') && request.method === 'DELETE') {
    response.writeHead(204);
    response.end();
    return;
  }
  if (path.endsWith('/uc/passkeys') && request.method === 'GET') {
    return send(JSON.stringify([]));
  }
  if (path.endsWith('/uc/passkeys/registration/options')) {
    return send(
      JSON.stringify({
        challenge: 'bW9jay1jaGFsbGVuZ2U',
        challengeId: 'mock-challenge',
        timeout: 60000,
        attestation: 'none',
        rp: { name: 'BrainID', id: 'localhost' },
        user: { id: 'ZGVtby11c2Vy', name: 'demo', displayName: '演示账号' },
        pubKeyCredParams: [{ type: 'public-key', alg: -7 }],
        authenticatorSelection: {
          residentKey: 'preferred',
          userVerification: 'preferred',
          requireResidentKey: false
        },
        excludeCredentials: []
      })
    );
  }
  if (path.endsWith('/uc/passkeys/registration')) {
    return send(
      JSON.stringify({
        id: 'mock-passkey',
        credentialId: 'mock-credential',
        displayName: 'Mock passkey',
        deviceType: 'singleDevice',
        signatureCount: 0,
        createdDate: new Date().toISOString(),
        lastUsedDate: null
      })
    );
  }
  if (
    path.startsWith('/apis/brainid.tolim.cn/v1alpha1/uc/passkeys/') &&
    request.method === 'DELETE'
  ) {
    response.writeHead(204);
    response.end();
    return;
  }
  if (path.endsWith('/uc/socials')) {
    return send(JSON.stringify({ providers: ['wecom', 'feishu'], bindings: [] }));
  }
  if (path.endsWith('/uc/socials/authorize') || /\/uc\/socials\/[^/]+\/authorize$/.test(path)) {
    return send(JSON.stringify({ authorizeUrl: 'about:blank' }));
  }
  if (/\/uc\/socials\/[^/]+$/.test(path) && request.method === 'DELETE') {
    response.writeHead(204);
    response.end();
    return;
  }
  if (/\/uc\/oauth\/approval\/[^/]+$/.test(path) && request.method === 'POST') {
    return send(JSON.stringify('http://localhost:4201/done'));
  }
  if (/\/uc\/oauth\/approval\/[^/]+$/.test(path)) {
    return send(
      JSON.stringify({
        clientId: 'demo-app',
        appName: 'Demo App',
        iconBase64: null,
        scopes: ['openid', 'profile'],
        approvalPrompt: 'force'
      })
    );
  }
  if (path.endsWith('/login/get')) {
    return send(
      envelope({
        state: 'mock-state',
        captcha: 'NONE',
        inst: { id: 'mock-inst', name: 'BrainID', fullName: 'BrainID 身份平台' }
      })
    );
  }
  if (path.endsWith('/login/captcha')) {
    return send(envelope({ image: '', state: 'mock-state' }));
  }
  if (path.endsWith('/login/signin')) {
    return sendToken(
      token(payload.username === 'mfa' ? { twoFactor: 1, token: 'pending-token' } : {})
    );
  }
  if (path.endsWith('/login/mfa')) {
    return sendToken(token());
  }
  if (path.endsWith('/login/congress')) {
    const audience = (url.searchParams.get('audience') ?? 'MANAGEMENT').toUpperCase();
    const expectedPrefix = `${audience.toLowerCase()}:`;
    if (
      payload.congress === 'invalid-congress' ||
      !String(payload.congress ?? '').startsWith(expectedPrefix)
    ) {
      return send(
        JSON.stringify({
          type: 'about:blank',
          title: 'Bad Request',
          status: 400,
          detail: 'Invalid congress ticket',
          code: 'INVALID_CONGRESS',
          traceId: 'mock-trace'
        }),
        400
      );
    }
    if (audience === 'MANAGEMENT' && !isAdministrator()) {
      return send(failure('Administrator role required'));
    }
    return sendToken(token({ authorities: state.authorities }));
  }
  if (path.endsWith('/permissions/resources/fetch')) {
    return send(envelope(resourcePage(url.searchParams)));
  }
  if (path.endsWith('/permissions/resources/add') && request.method === 'POST') {
    const app = applications.find((application) => application.id === payload.appId);
    resources.push({
      ...payload,
      id: `res-${++resourceSequence}`,
      appName: app?.appName ?? payload.appName,
      status: payload.status ?? '1',
      modifiedDate: resourceTimestamp()
    });
    return send(envelope(null));
  }
  if (path.endsWith('/permissions/resources/update') && request.method === 'PUT') {
    const index = resources.findIndex((resource) => resource.id === payload.id);
    if (index >= 0) {
      resources[index] = { ...resources[index], ...payload, modifiedDate: resourceTimestamp() };
    }
    return send(envelope(null));
  }
  if (path.endsWith('/permissions/resources/delete') && request.method === 'DELETE') {
    for (const id of queryIds(url.searchParams)) {
      const index = resources.findIndex((resource) => resource.id === id);
      if (index >= 0) {
        resources.splice(index, 1);
      }
    }
    return send(envelope(null));
  }
  if (path.endsWith('/permissions/roles/fetch')) {
    return send(envelope(rolePage(url.searchParams)));
  }
  if (path.endsWith('/permissions/roles/add') && request.method === 'POST') {
    roles.push({
      ...payload,
      id: `role-${++roleSequence}`,
      roleCode: payload.roleCode || `ROLE_${roleSequence}`,
      isdefault: 0,
      modifiedDate: roleTimestamp()
    });
    return send(envelope(null));
  }
  if (path.endsWith('/permissions/roles/update') && request.method === 'PUT') {
    const index = roles.findIndex((role) => role.id === payload.id);
    if (index >= 0) {
      roles[index] = { ...roles[index], ...payload, modifiedDate: roleTimestamp() };
    }
    return send(envelope(null));
  }
  if (path.endsWith('/permissions/roles/delete') && request.method === 'DELETE') {
    for (const id of queryIds(url.searchParams)) {
      if (id === 'ROLE_ALL_USER' || id === 'ROLE_ADMINISTRATORS') {
        continue;
      }
      const index = roles.findIndex((role) => role.id === id);
      if (index >= 0) {
        roles.splice(index, 1);
      }
    }
    return send(envelope(null));
  }
  if (path.endsWith('/permissions/rolemembers/fetch')) {
    return send(envelope(roleMemberPage(url.searchParams)));
  }
  if (path.endsWith('/permissions/rolemembers/memberNotInRole')) {
    return send(envelope(roleMemberCandidates(url.searchParams)));
  }
  if (path.endsWith('/permissions/rolemembers/add') && request.method === 'POST') {
    const memberIds = String(payload.memberId ?? '').split(',');
    const memberNames = String(payload.memberName ?? '').split(',');
    memberIds.forEach((memberId, index) => {
      if (!memberId) {
        return;
      }
      const user = users.find((item) => item.id === memberId);
      roleMembers.push({
        id: `rm-${++roleMemberSequence}`,
        roleId: payload.roleId,
        roleName: payload.roleName,
        memberId,
        memberName: memberNames[index] ?? user?.displayName ?? '',
        username: user?.username ?? '',
        type: payload.type || 'USER',
        createdDate: roleTimestamp()
      });
    });
    return send(envelope(null));
  }
  if (path.endsWith('/permissions/rolemembers/delete') && request.method === 'DELETE') {
    for (const id of queryIds(url.searchParams)) {
      const index = roleMembers.findIndex((member) => member.id === id);
      if (index >= 0) {
        roleMembers.splice(index, 1);
      }
    }
    return send(envelope(null));
  }
  if (path.endsWith('/apps/init')) {
    return send(
      envelope({
        id: `app-${++applicationSequence}`,
        appName: '',
        protocol: 'Basic',
        secret: 'mock-app-secret',
        status: 1,
        visible: 1
      })
    );
  }
  if (path.endsWith('/apps/fetch')) {
    return send(envelope(applicationPage(url.searchParams)));
  }
  if (path.endsWith('/apps/add') && request.method === 'POST') {
    applications.push({
      ...payload,
      id: payload.id || `app-${++applicationSequence}`,
      status: payload.status ?? 1,
      visible: payload.visible ?? 1,
      modifiedDate: applicationTimestamp()
    });
    return send(envelope(null));
  }
  if (path.endsWith('/apps/update') && request.method === 'PUT') {
    const index = applications.findIndex((application) => application.id === payload.id);
    if (index >= 0) {
      applications[index] = {
        ...applications[index],
        ...payload,
        modifiedDate: applicationTimestamp()
      };
    }
    return send(envelope(null));
  }
  if (path.endsWith('/apps/delete') && request.method === 'DELETE') {
    for (const id of queryIds(url.searchParams)) {
      const index = applications.findIndex((application) => application.id === id);
      if (index >= 0) {
        applications.splice(index, 1);
      }
    }
    return send(envelope(null));
  }
  if (path.endsWith('/access/access/appsInGroup')) {
    const subjectType = url.searchParams.get('subjectType') ?? 'ALL';
    const subjectId = url.searchParams.get('subjectId') ?? '*';
    const includeDescendants = url.searchParams.get('includeDescendants') === 'true';
    const rows = accessGrants
      .filter((grant) => accessMatchesSubject(grant, subjectType, subjectId, includeDescendants))
      .map(accessGrantView)
      .filter((row) => row.status === 1);
    return send(legacyEnvelope(accessPage(rows, url.searchParams)));
  }
  if (path.endsWith('/access/access/appsNotInGroup')) {
    const subjectType = url.searchParams.get('subjectType') ?? 'ALL';
    const subjectId = url.searchParams.get('subjectId') ?? '*';
    const includeDescendants = url.searchParams.get('includeDescendants') === 'true';
    const rows = applications
      .filter((application) => application.status === 1)
      .filter(
        (application) =>
          !accessGrants.some(
            (grant) =>
              grant.appId === application.id &&
              accessMatchesSubject(grant, subjectType, subjectId, includeDescendants)
          )
      )
      .map(accessCandidateView);
    return send(legacyEnvelope(accessPage(rows, url.searchParams)));
  }
  if (path.endsWith('/access/access/add') && request.method === 'POST') {
    const subjectType = payload.subjectType ?? 'GROUP';
    const subjectId = payload.subjectId ?? payload.groupId ?? '*';
    const includeDescendants = payload.includeDescendants ? 1 : 0;
    for (const appId of String(payload.appId ?? '')
      .split(',')
      .map((value) => value.trim())
      .filter(Boolean)) {
      const exists = accessGrants.some(
        (grant) =>
          grant.appId === appId &&
          grant.subjectType === subjectType &&
          grant.subjectId === subjectId
      );
      if (!exists) {
        accessGrants.push({
          id: `access-${++accessGrantSequence}`,
          appId,
          subjectType,
          subjectId,
          includeDescendants,
          status: 1
        });
      }
    }
    return send(envelope(null));
  }
  if (path.endsWith('/access/access/delete') && request.method === 'DELETE') {
    for (const id of queryIds(url.searchParams)) {
      const index = accessGrants.findIndex((grant) => grant.id === id);
      if (index >= 0) {
        accessGrants.splice(index, 1);
      }
    }
    return send(envelope(null));
  }
  if (path.endsWith('/config/institutions/get')) {
    return send(envelope(institution));
  }
  if (path.endsWith('/config/institutions/update') && request.method === 'PUT') {
    for (const key of Object.keys(institution)) {
      if (key !== 'id' && typeof payload[key] === 'string') {
        institution[key] = payload[key];
      }
    }
    return send(envelope(null));
  }
  if (path.endsWith('/access/session/fetch')) {
    return send(envelope(sessionPage(url.searchParams)));
  }
  if (path.endsWith('/access/session/terminate') && request.method === 'POST') {
    const ids = new Set(
      String(url.searchParams.get('ids') ?? '')
        .split(',')
        .map((value) => value.trim())
        .filter(Boolean)
    );
    for (let index = loginSessions.length - 1; index >= 0; index -= 1) {
      if (ids.has(loginSessions[index].sessionId)) {
        loginSessions.splice(index, 1);
      }
    }
    return send(envelope(null));
  }
  if (path.endsWith('/config/synchronizers/fetch')) {
    return send(envelope(synchronizerPage(url.searchParams)));
  }
  if (path.includes('/config/synchronizers/get/')) {
    const id = path.split('/').pop();
    const synchronizer = synchronizers.find((item) => item.id === id);
    return synchronizer
      ? send(envelope(synchronizer))
      : send(failure('Synchronizer was not found'));
  }
  if (path.endsWith('/config/synchronizers/add') && request.method === 'POST') {
    synchronizers.push({
      ...payload,
      id: `sync-${++synchronizerSequence}`,
      status: payload.status ?? '1',
      sslSwitch: payload.sslSwitch ?? '0',
      createdBy: 'admin',
      modifiedBy: 'admin',
      createdDate: synchronizerTimestamp(),
      modifiedDate: synchronizerTimestamp(),
      instId: 'mock-inst',
      instName: 'BrainID'
    });
    return send(envelope(null));
  }
  if (path.endsWith('/config/synchronizers/update') && request.method === 'PUT') {
    const index = synchronizers.findIndex((item) => item.id === payload.id);
    if (index >= 0) {
      synchronizers[index] = {
        ...synchronizers[index],
        ...payload,
        modifiedBy: 'admin',
        modifiedDate: synchronizerTimestamp()
      };
    }
    return send(envelope(null));
  }
  if (path.endsWith('/config/synchronizers/delete') && request.method === 'DELETE') {
    for (const id of queryIds(url.searchParams)) {
      const index = synchronizers.findIndex((item) => item.id === id);
      if (index >= 0) {
        synchronizers.splice(index, 1);
      }
    }
    return send(envelope(null));
  }
  if (path.endsWith('/config/synchronizers/synchr') && request.method === 'POST') {
    const id = url.searchParams.get('id');
    const synchronizer = synchronizers.find((item) => item.id === id);
    if (!synchronizer) {
      return send(failure('Synchronizer was not found'));
    }
    synchronizer.modifiedBy = 'admin';
    synchronizer.modifiedDate = synchronizerTimestamp();
    return send(envelope(null));
  }
  if (path.endsWith('/config/connectors/fetch')) {
    return send(envelope(connectorPage(url.searchParams)));
  }
  if (path.includes('/config/connectors/get/')) {
    const id = path.split('/').pop();
    const connector = connectors.find((item) => item.id === id);
    return connector ? send(envelope(connector)) : send(failure('Connector was not found'));
  }
  if (path.endsWith('/config/connectors/add') && request.method === 'POST') {
    connectors.push({
      ...payload,
      id: `conn-${++connectorSequence}`,
      justInTime: payload.justInTime ?? 0,
      status: payload.status ?? '1',
      createdBy: 'admin',
      modifiedBy: 'admin',
      createdDate: connectorTimestamp(),
      modifiedDate: connectorTimestamp(),
      instId: 'mock-inst',
      instName: 'BrainID'
    });
    return send(envelope(null));
  }
  if (path.endsWith('/config/connectors/update') && request.method === 'PUT') {
    const index = connectors.findIndex((item) => item.id === payload.id);
    if (index >= 0) {
      connectors[index] = {
        ...connectors[index],
        ...payload,
        modifiedBy: 'admin',
        modifiedDate: connectorTimestamp()
      };
    }
    return send(envelope(null));
  }
  if (path.endsWith('/config/connectors/delete') && request.method === 'DELETE') {
    for (const id of queryIds(url.searchParams)) {
      const index = connectors.findIndex((item) => item.id === id);
      if (index >= 0) {
        connectors.splice(index, 1);
      }
    }
    return send(envelope(null));
  }
  if (path.endsWith('/config/socialsprovider/fetch')) {
    return send(envelope(socialProviderPage(url.searchParams)));
  }
  if (path.includes('/config/socialsprovider/get/')) {
    const id = path.split('/').pop();
    const provider = socialProviders.find((item) => item.id === id);
    return provider ? send(envelope(provider)) : send(failure('Social provider was not found'));
  }
  if (path.endsWith('/config/socialsprovider/add') && request.method === 'POST') {
    socialProviders.push({
      ...payload,
      id: `social-${++socialProviderSequence}`,
      display: payload.display ?? 'false',
      scanCode: payload.scanCode ?? 'false',
      sortIndex: payload.sortIndex ?? 1,
      status: payload.status ?? 1,
      instId: 'mock-inst',
      instName: 'BrainID',
      createdBy: 'admin',
      modifiedBy: 'admin',
      createdDate: socialProviderTimestamp(),
      modifiedDate: socialProviderTimestamp()
    });
    return send(envelope(null));
  }
  if (path.endsWith('/config/socialsprovider/update') && request.method === 'PUT') {
    const index = socialProviders.findIndex((item) => item.id === payload.id);
    if (index >= 0) {
      const current = socialProviders[index];
      socialProviders[index] = {
        ...current,
        ...payload,
        clientSecret: payload.clientSecret || current.clientSecret,
        modifiedBy: 'admin',
        modifiedDate: socialProviderTimestamp()
      };
    }
    return send(envelope(null));
  }
  if (path.endsWith('/config/socialsprovider/delete') && request.method === 'DELETE') {
    for (const id of queryIds(url.searchParams)) {
      const index = socialProviders.findIndex((item) => item.id === id);
      if (index >= 0) {
        socialProviders.splice(index, 1);
      }
    }
    return send(envelope(null));
  }
  if (path.endsWith('/config/ldapcontext/get')) {
    return send(envelope(ldapContext));
  }
  if (path.endsWith('/config/ldapcontext/update') && request.method === 'PUT') {
    ldapContext = {
      ...ldapContext,
      ...payload,
      id: 'mock-inst',
      instId: 'mock-inst',
      instName: 'BrainID',
      modifiedBy: 'admin',
      modifiedDate: new Date().toISOString().slice(0, 19).replace('T', ' ')
    };
    return send(envelope(null));
  }
  if (path.endsWith('/config/ldapcontext/test') && request.method === 'POST') {
    const valid =
      String(ldapContext.providerUrl ?? '')
        .toLowerCase()
        .startsWith('ldap') &&
      Boolean(ldapContext.principal) &&
      Boolean(ldapContext.credentials) &&
      !String(ldapContext.providerUrl ?? '').includes('invalid');
    return send(valid ? envelope(null) : failure('LDAP connection failed'));
  }
  if (path.endsWith('/config/emailsenders/get')) {
    return send(envelope(emailSenderConfig));
  }
  if (path.endsWith('/config/emailsenders/update') && request.method === 'PUT') {
    emailSenderConfig = {
      ...emailSenderConfig,
      ...payload,
      id: 'mock-inst',
      instId: 'mock-inst',
      instName: 'BrainID',
      modifiedBy: 'admin',
      modifiedDate: new Date().toISOString().slice(0, 19).replace('T', ' ')
    };
    return send(envelope(null));
  }
  if (path.endsWith('/config/smsprovider/get')) {
    return send(envelope(smsProviderConfig));
  }
  if (path.endsWith('/config/smsprovider/update') && request.method === 'PUT') {
    smsProviderConfig = {
      ...smsProviderConfig,
      ...payload,
      id: 'mock-inst',
      instId: 'mock-inst',
      instName: 'BrainID',
      modifiedBy: 'admin',
      modifiedDate: new Date().toISOString().slice(0, 19).replace('T', ' ')
    };
    return send(envelope(null));
  }
  if (path.endsWith('/config/passwordpolicy/get')) {
    return send(envelope(passwordPolicyConfig));
  }
  if (path.endsWith('/config/passwordpolicy/update') && request.method === 'PUT') {
    for (const key of [
      'minLength',
      'maxLength',
      'lowerCase',
      'upperCase',
      'digits',
      'specialChar',
      'attempts',
      'duration',
      'expiration',
      'history',
      'dictionary',
      'alphabetical',
      'numerical',
      'qwerty',
      'occurances'
    ]) {
      if (typeof payload[key] === 'number') {
        passwordPolicyConfig[key] = payload[key];
      }
    }
    passwordPolicyConfig.randomPasswordLength = Math.round(
      (passwordPolicyConfig.maxLength + passwordPolicyConfig.minLength) / 2
    );
    return send(envelope(null));
  }
  if (path.endsWith('/historys/loginHistory/fetch')) {
    return send(
      envelope(
        historyPage(loginHistories, url.searchParams, {
          keywordKey: 'username',
          keywordField: 'username',
          dateField: 'loginTime'
        })
      )
    );
  }
  if (path.endsWith('/historys/loginAppsHistory/fetch')) {
    return send(
      envelope(
        historyPage(loginAppsHistories, url.searchParams, {
          keywordKey: 'displayName',
          keywordField: 'displayName',
          dateField: 'loginTime'
        })
      )
    );
  }
  if (path.endsWith('/historys/synchronizerHistory/fetch')) {
    return send(
      envelope(
        historyPage(synchronizerHistories, url.searchParams, {
          keywordKey: 'objectName',
          keywordField: 'objectName',
          exact: true,
          dateField: 'syncTime'
        })
      )
    );
  }
  if (path.endsWith('/historys/connectorHistory/fetch')) {
    return send(
      envelope(
        historyPage(connectorHistories, url.searchParams, {
          keywordKey: 'objectName',
          keywordField: 'objectName',
          exact: true,
          dateField: 'syncTime'
        })
      )
    );
  }
  if (path.endsWith('/historys/systemLogs/fetch')) {
    return send(
      envelope(
        historyPage(systemLogs, url.searchParams, {
          keywordKey: 'username',
          keywordField: 'username',
          exact: true,
          dateField: 'executeTime'
        })
      )
    );
  }
  if (path.endsWith('/access/groupmembers/fetch')) {
    return send(envelope(groupMemberPage(url.searchParams)));
  }
  if (path.endsWith('/access/groupmembers/memberIn')) {
    const username = url.searchParams.get('username');
    const groupId = url.searchParams.get('groupId');
    const filtered = groupMembers.filter(
      (member) =>
        (!username || member.username === username) && (!groupId || member.groupId === groupId)
    );
    return send(
      envelope({
        page: 1,
        size: filtered.length,
        records: filtered.length,
        total: filtered.length,
        totalPage: 1,
        rows: filtered
      })
    );
  }
  if (path.endsWith('/access/groupmembers/memberNotIn')) {
    return send(envelope(groupMemberCandidates(url.searchParams)));
  }
  if (path.endsWith('/access/groupmembers/addMember2Groups') && request.method === 'POST') {
    const user = users.find((item) => item.username === payload.username);
    for (const groupId of String(payload.groupId ?? '').split(',')) {
      const group = groups.find((item) => item.id === groupId);
      if (!user || !group) {
        continue;
      }
      if (
        groupMembers.some((member) => member.groupId === group.id && member.memberId === user.id)
      ) {
        continue;
      }
      groupMembers.push({
        id: `gm-${++groupMemberSequence}`,
        groupId: group.id,
        groupName: group.groupName,
        memberId: user.id,
        memberName: user.displayName,
        type: 'USER',
        username: user.username,
        displayName: user.displayName,
        email: user.email,
        mobile: user.mobile,
        department: user.department,
        status: user.status,
        createdDate: groupTimestamp()
      });
    }
    return send(envelope(null));
  }
  if (path.endsWith('/access/groupmembers/add') && request.method === 'POST') {
    const group = groups.find((item) => item.id === payload.groupId);
    const memberIds = String(payload.memberId ?? '').split(',');
    const memberNames = String(payload.memberName ?? '').split(',');
    memberIds.forEach((memberId, index) => {
      if (!memberId) {
        return;
      }
      const user = users.find((item) => item.id === memberId);
      groupMembers.push({
        id: `gm-${++groupMemberSequence}`,
        groupId: payload.groupId,
        groupName: group?.groupName ?? payload.groupName,
        memberId,
        memberName: memberNames[index] ?? user?.displayName ?? '',
        type: payload.type || 'USER',
        username: user?.username ?? '',
        displayName: user?.displayName ?? memberNames[index] ?? '',
        email: user?.email ?? '',
        mobile: user?.mobile ?? '',
        department: user?.department ?? '',
        status: user?.status ?? 1,
        createdDate: groupTimestamp()
      });
    });
    return send(envelope(null));
  }
  if (path.endsWith('/access/groupmembers/delete') && request.method === 'DELETE') {
    for (const id of queryIds(url.searchParams)) {
      const index = groupMembers.findIndex((member) => member.id === id);
      if (index >= 0) {
        groupMembers.splice(index, 1);
      }
    }
    return send(envelope(null));
  }
  if (path.endsWith('/access/groups/fetch')) {
    return send(envelope(groupPage(url.searchParams)));
  }
  if (path.endsWith('/access/groups/add') && request.method === 'POST') {
    groups.push({
      ...payload,
      id: `group-${++groupSequence}`,
      groupCode: payload.groupCode || `GROUP_${groupSequence}`,
      isdefault: 0,
      modifiedDate: groupTimestamp()
    });
    return send(envelope(null));
  }
  if (path.endsWith('/access/groups/update') && request.method === 'PUT') {
    const index = groups.findIndex((group) => group.id === payload.id);
    if (index >= 0) {
      groups[index] = { ...groups[index], ...payload, modifiedDate: groupTimestamp() };
    }
    return send(envelope(null));
  }
  if (path.endsWith('/access/groups/delete') && request.method === 'DELETE') {
    for (const id of queryIds(url.searchParams)) {
      if (id === 'ROLE_ALL_USER' || id === 'ROLE_ADMINISTRATORS') {
        continue;
      }
      const index = groups.findIndex((group) => group.id === id);
      if (index >= 0) {
        groups.splice(index, 1);
      }
    }
    return send(envelope(null));
  }
  if (path.includes('/users/getByUsername/')) {
    const username = decodeURIComponent(path.split('/').pop());
    const user = users.find((item) => item.username === username);
    return user ? send(envelope(userWithOrganization(user))) : send(failure('User was not found'));
  }
  if (path.includes('/users/get/')) {
    const id = decodeURIComponent(path.split('/').pop());
    const user = users.find((item) => item.id === id);
    return user ? send(envelope(userWithOrganization(user))) : send(failure('User was not found'));
  }
  if (/\/users\/[^/]+\/tags\/[^/]+$/.test(path) && request.method === 'DELETE') {
    const parts = path.split('/');
    const userId = decodeURIComponent(parts[parts.length - 3]);
    const tagId = decodeURIComponent(parts[parts.length - 1]);
    const index = userTagAssignments.findIndex(
      (item) => item.userId === userId && item.tagId === tagId
    );
    if (index >= 0) {
      userTagAssignments.splice(index, 1);
    }
    return send(null);
  }
  if (/\/users\/[^/]+\/tags$/.test(path)) {
    const parts = path.split('/');
    const userId = decodeURIComponent(parts[parts.length - 2]);
    if (request.method === 'POST') {
      const tag = userTags.find((item) => item.id === payload.tagId);
      if (!tag) {
        return send(failure('User tag was not found'));
      }
      if (!userTagAssignments.some((item) => item.userId === userId && item.tagId === tag.id)) {
        userTagAssignments.push({ userId, tagId: tag.id });
      }
      return send(JSON.stringify(tag));
    }
    const rows = userTagAssignments
      .filter((item) => item.userId === userId)
      .map((item) => userTags.find((tag) => tag.id === item.tagId))
      .filter(Boolean);
    return send(
      JSON.stringify({
        page: 1,
        size: rows.length,
        records: rows.length,
        total: rows.length,
        totalPage: 1,
        rows
      })
    );
  }
  if (path.endsWith('/users/fetch')) {
    return send(envelope(userPage(url.searchParams)));
  }
  if (path.endsWith('/users/randomPassword')) {
    return send(envelope('BrainID@2026'));
  }
  if (path.endsWith('/users/add') && request.method === 'POST') {
    users.push({
      ...payload,
      id: `user-${++userSequence}`,
      status: payload.status ?? 1,
      lastLoginTime: payload.lastLoginTime ?? '',
      createdDate: userTimestamp(),
      modifiedDate: userTimestamp()
    });
    return send(envelope(null));
  }
  if (path.endsWith('/users/import') && request.method === 'POST') {
    users.push({
      id: `user-${++userSequence}`,
      username: `imported-${userSequence}`,
      displayName: `Imported User ${userSequence}`,
      email: `imported-${userSequence}@brainid.test`,
      mobile: '',
      employeeNumber: '',
      department: '',
      userType: 'Employee',
      status: 1,
      lastLoginTime: '',
      createdDate: userTimestamp(),
      modifiedDate: userTimestamp()
    });
    return send(envelope(null));
  }
  if (path.endsWith('/users/update') && request.method === 'PUT') {
    const index = users.findIndex((user) => user.id === payload.id);
    if (index >= 0) {
      users[index] = { ...users[index], ...payload, modifiedDate: userTimestamp() };
    }
    return send(envelope(null));
  }
  if (path.endsWith('/users/delete') && request.method === 'DELETE') {
    for (const id of queryIds(url.searchParams)) {
      const index = users.findIndex((user) => user.id === id);
      if (index >= 0) {
        users.splice(index, 1);
      }
    }
    return send(envelope(null));
  }
  if (path.endsWith('/users/changePassword') && request.method === 'PUT') {
    return send(envelope(null));
  }
  if (path.endsWith('/users/updateStatus') && request.method === 'POST') {
    const id = url.searchParams.get('id');
    const status = Number(url.searchParams.get('status'));
    const user = users.find((item) => item.id === id);
    if (user) {
      user.status = status;
      user.modifiedDate = userTimestamp();
    }
    return send(envelope(null));
  }
  if (path.endsWith('/user-tags')) {
    if (request.method === 'GET') {
      const page = Math.max(1, Number(url.searchParams.get('page') ?? 1));
      const size = Math.max(1, Number(url.searchParams.get('size') ?? 20));
      const keyword = (url.searchParams.get('name') ?? '').trim().toLowerCase();
      const filtered = userTags
        .filter((tag) => !keyword || tag.name.toLowerCase().includes(keyword))
        .sort((left, right) => right.createdDate.localeCompare(left.createdDate));
      const start = (page - 1) * size;
      const rows = filtered.slice(start, start + size);
      return send(
        JSON.stringify({
          page,
          size,
          records: rows.length,
          total: filtered.length,
          totalPage: Math.max(1, Math.ceil(filtered.length / size)),
          rows
        })
      );
    }
    if (request.method === 'POST') {
      const tag = {
        id: `tag-${++userTagSequence}`,
        name: payload.name,
        color: payload.color ?? '',
        status: payload.status ?? 1,
        createdBy: 'admin',
        createdDate: userTimestamp()
      };
      userTags.push(tag);
      return send(JSON.stringify(tag));
    }
  }
  if (path.includes('/user-tags/') && request.method === 'PUT') {
    const id = decodeURIComponent(path.split('/').pop());
    const tag = userTags.find((item) => item.id === id);
    if (tag) {
      tag.name = payload.name;
      tag.color = payload.color ?? '';
      tag.status = payload.status ?? tag.status;
    }
    return send(JSON.stringify(tag));
  }
  if (path.includes('/user-tags/') && request.method === 'DELETE') {
    const id = decodeURIComponent(path.split('/').pop());
    const index = userTags.findIndex((item) => item.id === id);
    if (index >= 0) {
      userTags.splice(index, 1);
      for (let cursor = userTagAssignments.length - 1; cursor >= 0; cursor -= 1) {
        if (userTagAssignments[cursor].tagId === id) {
          userTagAssignments.splice(cursor, 1);
        }
      }
    }
    return send(null);
  }
  if (path.endsWith('/invitations')) {
    if (request.method === 'GET') {
      const page = Math.max(1, Number(url.searchParams.get('page') ?? 1));
      const size = Math.max(1, Number(url.searchParams.get('size') ?? 20));
      const status = (url.searchParams.get('status') ?? '').toUpperCase();
      const email = (url.searchParams.get('email') ?? '').trim().toLowerCase();
      const filtered = invitations
        .filter(
          (invitation) =>
            (!status || invitation.status === status) &&
            (!email || invitation.email.toLowerCase().includes(email))
        )
        .sort((left, right) => right.createdDate.localeCompare(left.createdDate));
      const start = (page - 1) * size;
      const rows = filtered.slice(start, start + size).map(invitationWithOrganization);
      return send(
        JSON.stringify({
          page,
          size,
          total: filtered.length,
          totalPage: Math.max(1, Math.ceil(filtered.length / size)),
          rows
        })
      );
    }
    if (request.method === 'POST') {
      const organization = organizations.find((item) => item.id === payload.orgId);
      const invitation = {
        id: `inv-${++invitationSequence}`,
        email: String(payload.email ?? '').toLowerCase(),
        orgId: payload.orgId,
        status: 'PENDING',
        expires: new Date(Date.now() + 72 * 3600 * 1000).toISOString(),
        invitedBy: 'admin',
        createdDate: new Date().toISOString(),
        acceptedDate: null
      };
      invitations.push(invitation);
      return send(
        JSON.stringify({
          ...invitation,
          orgName: organization?.orgName ?? null,
          token: `mock-invitation-token-${invitation.id}`
        })
      );
    }
  }
  if (path.includes('/invitations/') && request.method === 'DELETE') {
    const id = decodeURIComponent(path.split('/').pop());
    const invitation = invitations.find((item) => item.id === id);
    if (invitation) {
      invitation.status = 'REVOKED';
    }
    return send(null);
  }
  if (path.endsWith('/orgs/fetch')) {
    return send(envelope(organizationPage(url.searchParams)));
  }
  if (path.includes('/orgs/get/')) {
    const id = decodeURIComponent(path.split('/').pop());
    const organization = organizations.find((item) => item.id === id);
    return organization
      ? send(envelope(organization))
      : send(failure('Organization was not found'));
  }
  if (path.endsWith('/orgs/tree')) {
    return send(envelope(organizationTree()));
  }
  if (path.endsWith('/orgs/query')) {
    return send(envelope(organizations));
  }
  if (path.endsWith('/orgs/add') && request.method === 'POST') {
    const parent = organizations.find((organization) => organization.id === payload.parentId);
    organizations.push({
      ...payload,
      id: `org-${++organizationSequence}`,
      parentName: parent?.orgName ?? '',
      createdDate: organizationTimestamp(),
      modifiedDate: organizationTimestamp()
    });
    return send(envelope(null));
  }
  if (path.endsWith('/orgs/update') && request.method === 'PUT') {
    const index = organizations.findIndex((organization) => organization.id === payload.id);
    if (index >= 0) {
      const parent = organizations.find((organization) => organization.id === payload.parentId);
      organizations[index] = {
        ...organizations[index],
        ...payload,
        parentName: parent?.orgName ?? '',
        modifiedDate: organizationTimestamp()
      };
    }
    return send(envelope(null));
  }
  if (path.endsWith('/orgs/delete') && request.method === 'DELETE') {
    const ids = url.searchParams.getAll('ids');
    if (ids.length === 0) {
      const raw = url.searchParams.get('ids');
      if (raw) {
        ids.push(...raw.split(','));
      }
    }
    const hasChildren = ids.some((id) =>
      organizations.some((organization) => organization.parentId === id)
    );
    if (hasChildren) {
      return send(
        JSON.stringify({
          type: 'about:blank',
          title: 'Bad Request',
          status: 400,
          detail: 'Organizations with child organizations cannot be deleted',
          code: 'ORGANIZATION_HAS_CHILDREN',
          traceId: 'mock-trace'
        }),
        400
      );
    }
    for (const id of ids) {
      const index = organizations.findIndex((organization) => organization.id === id);
      if (index >= 0) {
        organizations.splice(index, 1);
      }
    }
    return send(envelope(null));
  }
  if (path.endsWith('/about') && request.method === 'GET') {
    const features = [
      ['users', 'identity'],
      ['organizations', 'identity'],
      ['groups', 'identity'],
      ['user-tags', 'identity'],
      ['invitations', 'identity'],
      ['oauth-oidc', 'authentication'],
      ['saml', 'authentication'],
      ['wsfed', 'authentication'],
      ['cas', 'authentication'],
      ['jwt', 'authentication'],
      ['upstream-idps', 'federation'],
      ['social-login', 'federation'],
      ['ldap', 'federation'],
      ['scim', 'federation'],
      ['rbac', 'authorization'],
      ['policies', 'authorization'],
      ['grants', 'authorization'],
      ['access-reviews', 'authorization'],
      ['mfa', 'security'],
      ['passkeys', 'security'],
      ['device-trust', 'security'],
      ['face-verification', 'security'],
      ['risk-rules', 'security'],
      ['signing-keys', 'security'],
      ['sessions', 'security'],
      ['audit-events', 'operations'],
      ['webhooks', 'operations'],
      ['event-sourcing', 'operations'],
      ['siem', 'operations'],
      ['notifications', 'operations'],
      ['migrations', 'operations'],
      ['radius', 'operations'],
      ['gdpr', 'operations'],
      ['quick-actions', 'platform'],
      ['app-catalog', 'platform']
    ].map(([key, category]) => ({ key, category }));
    return send(
      envelope({
        product: 'BrainID MGPT',
        edition: 'Community Edition',
        version: '0.1.0-alpha.1',
        apiVersion: '/apis/brainid.tolim.cn/v1alpha1',
        runtime: {
          javaVersion: '25',
          javaVendor: 'Mock Runtime',
          springBootVersion: '4.2',
          operatingSystem: 'mock'
        },
        features
      })
    );
  }
  if (path.endsWith('/quick-actions') && request.method === 'GET') {
    const rows = [...quickActions].sort((left, right) => left.sortIndex - right.sortIndex);
    return send(
      envelope({
        page: 1,
        total: rows.length,
        totalPage: 1,
        records: rows.length,
        rows
      })
    );
  }
  if (path.endsWith('/quick-actions') && request.method === 'POST') {
    const created = {
      id: `quick-${++quickActionSequence}`,
      label: payload.label,
      description: payload.description ?? null,
      icon: payload.icon ?? null,
      target: payload.target,
      type: payload.type ?? 'INTERNAL',
      sortIndex: quickActions.reduce((max, item) => Math.max(max, item.sortIndex), -1) + 1,
      createdBy: 'demo',
      createdDate: new Date().toISOString(),
      modifiedBy: null,
      modifiedDate: null
    };
    quickActions.push(created);
    return send(envelope(created), 201);
  }
  const quickActionMatch = path.match(/\/quick-actions\/([^/]+)$/);
  if (quickActionMatch && request.method === 'PUT') {
    const id = decodeURIComponent(quickActionMatch[1]);
    const index = quickActions.findIndex((item) => item.id === id);
    if (index < 0) {
      return send(
        JSON.stringify({
          type: 'about:blank',
          title: 'Not Found',
          status: 404,
          detail: 'Quick action was not found',
          code: 'QUICK_ACTION_NOT_FOUND',
          traceId: 'mock-trace'
        }),
        404
      );
    }
    quickActions[index] = {
      ...quickActions[index],
      ...payload,
      id,
      modifiedBy: 'demo',
      modifiedDate: new Date().toISOString()
    };
    return send(envelope(quickActions[index]));
  }
  if (quickActionMatch && request.method === 'DELETE') {
    const id = decodeURIComponent(quickActionMatch[1]);
    const index = quickActions.findIndex((item) => item.id === id);
    if (index >= 0) {
      quickActions.splice(index, 1);
    }
    return send('', 204);
  }
  if (path.endsWith('/dashboard')) {
    const authorization = String(request.headers.authorization ?? '');
    if (authorization.includes('mock-access-token-expired')) {
      return send(
        JSON.stringify({
          type: 'about:blank',
          title: 'Unauthorized',
          status: 401,
          detail: 'Access token expired',
          code: 'UNAUTHORIZED',
          traceId: 'mock-trace'
        }),
        401
      );
    }
    return send(envelope(dashboard()));
  }
  if (path.includes('/sign/logon/oauth20/authorize/')) {
    const provider = path.split('/').pop();
    return send(
      envelope(`${appOrigin}/passport/callback/${provider}?code=mock-code&state=mock-state`)
    );
  }
  if (path.includes('/sign/logon/oauth20/callback/')) {
    return sendToken(token());
  }
  if (path.endsWith('/sign/logout')) {
    state.remembered = false;
    return send(envelope(null), 200, { 'set-cookie': refreshCookie('', 0) });
  }
  if (path.endsWith('/logout')) {
    return send(envelope(null), 200, { 'set-cookie': refreshCookie('', 0) });
  }
  if (path.endsWith('/sign/captcha')) {
    return send(envelope({ image: '', state: 'mock-state' }));
  }
  return send(envelope(null));
});

server.listen(port, () => {
  console.log(`BrainID mock API listening on http://localhost:${port}`);
});
