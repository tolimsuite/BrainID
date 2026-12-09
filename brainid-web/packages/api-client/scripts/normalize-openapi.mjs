import { readFileSync, writeFileSync } from 'node:fs';

const [input, output] = process.argv.slice(2);

if (!input || !output) {
  throw new Error('Usage: normalize-openapi.mjs <input> <output>');
}

const document = JSON.parse(readFileSync(input, 'utf8'));
const methods = new Set(['delete', 'get', 'head', 'options', 'patch', 'post', 'put']);

const TAG_ALIASES = new Map([
  ['访问控制', 'AccessControl'],
  ['组成员', 'GroupMembers'],
  ['用户组', 'Groups'],
  ['会话', 'Sessions'],
  ['账户', 'Accounts'],
  ['应用', 'Apps'],
  ['CAS 详情', 'AppsCasDetails'],
  ['扩展 API 详情', 'AppsExtendApiDetails'],
  ['表单认证详情', 'AppsFormBasedDetails'],
  ['JWT 详情', 'AppsJwtDetails'],
  ['OAuth 2.0 详情', 'AppsOauth20Details'],
  ['Token 认证详情', 'AppsTokenBasedDetails'],
  ['应用清单', 'AppManifest'],
  ['令牌刷新', 'TokenRefresh'],
  ['CAS 认证', 'AuthzCas'],
  ['授权凭证', 'AuthzCredential'],
  ['OAuth 2.0 认证', 'AuthzOauth20'],
  ['OAuth 2.0 授权确认', 'AuthzOauth20Approval'],
  ['令牌撤销', 'TokenRevoke'],
  ['令牌密钥', 'TokenKey'],
  ['适配器', 'Adapters'],
  ['连接器', 'Connectors'],
  ['邮件发送', 'EmailSenders'],
  ['机构', 'Institutions'],
  ['LDAP 上下文', 'LdapContext'],
  ['密码策略', 'PasswordPolicy'],
  ['短信服务商', 'SmsProviders'],
  ['社交服务商', 'SocialProviders'],
  ['同步器', 'Synchronizers'],
  ['同步映射', 'SynchronizerMappings'],
  ['仪表盘', 'Dashboard'],
  ['监控', 'Monitor'],
  ['日志', 'Logs'],
  ['开放平台', 'OpenPlatform'],
  ['验证安全', 'VerificationSecurity'],
  ['验证码配置', 'VerificationChannels'],
  ['验证记录', 'VerificationRecords'],
  ['同步', 'SyncEndpoints'],
  ['系统参数', 'SystemParameters'],
  ['文件上传', 'Files'],
  ['历史记录', 'History'],
  ['验证码', 'Captcha'],
  ['登录', 'Login'],
  ['扫码登录', 'QrCodeLogin'],
  ['社交登录', 'SocialLogin'],
  ['登出', 'Logout'],
  ['JWT 令牌', 'JwtMetadata'],
  ['授权决策', 'AuthorizationDecisions'],
  ['在线 Ticket', 'OnlineTicket'],
  ['集成', 'Integrations'],
  ['租户', 'Tenants'],
  ['组织', 'Organizations'],
  ['授权模拟', 'AuthorizationSimulation'],
  ['数据策略', 'DataPolicies'],
  ['权限', 'Permissions'],
  ['权限角色', 'PermissionRoles'],
  ['资源', 'Resources'],
  ['角色成员', 'RoleMembers'],
  ['角色', 'Roles'],
  ['用户', 'Users'],
  ['IP 规则', 'IpRules'],
  ['OAuth 2.0 动态客户端注册', 'Oauth20DynamicClientRegistration'],
  ['OAuth 2.0 客户端发起认证', 'Oauth20ClientInitiated'],
  ['OAuth 2.0 推送授权请求', 'Oauth20Par'],
  ['OAuth 2.0 设备授权', 'Oauth20Device'],
  ['OAuth 2.0 设备授权确认', 'Oauth20DeviceApproval'],
  ['Open API 用户', 'OpenApiUsers'],
  ['Open API 用户组', 'OpenApiGroups'],
  ['Open API 策略', 'OpenApiPolicies'],
  ['Open API 组织', 'OpenApiOrganizations'],
  ['Open API 角色', 'OpenApiRoles'],
  ['OpenID CIBA 认证确认', 'OidcCibaApproval'],
  ['RADIUS 服务', 'Radius'],
  ['SCIM 服务配置', 'ScimServiceProviderConfig'],
  ['SCIM 用户', 'ScimUsers'],
  ['SCIM 用户组', 'ScimGroups'],
  ['SCIM 组织', 'ScimOrganizations'],
  ['SCIM 连接', 'ScimConnections'],
  ['UC个人中心', 'UC'],
  ['Webhook 订阅', 'Webhooks'],
  ['事件', 'Events'],
  ['事件溯源', 'Eventsourcing'],
  ['同步 CDC', 'SyncCdc'],
  ['同步 Webhook', 'SyncWebhooks'],
  ['安全仪表盘', 'SecurityDashboard'],
  ['授权', 'Grants'],
  ['操作', 'Actions'],
  ['登录风险', 'LoginRisk'],
  ['目录服务', 'Directory'],
  ['策略', 'Policies'],
  ['组织域名', 'OrgDomains'],
  ['账号生命周期', 'AccountLifecycle'],
  ['通知日志', 'NotificationLogs'],
  ['通知模板', 'NotificationTemplates'],
  ['邀请', 'Invitations'],
  ['配额', 'Quotas'],
  ['限流', 'RateLimits'],
  ['风险概览', 'RiskSummary'],
  ['认证会话', 'Sessions'],
  ['密码重置', 'PasswordReset'],
  ['OAuth 2.0 授权', 'AuthzOauth20'],
  ['OAuth 2.0 令牌', 'OAuth20Token'],
  ['OpenID Connect 认证', 'OpenIDConnect'],
  ['SAML 2.0 认证', 'SAML20'],
  ['SCIM 2.0 目录', 'Scim']
]);

for (const [path, pathItem] of Object.entries(document.paths ?? {})) {
  const pathParameters = pathItem.parameters ?? [];

  for (const [method, operation] of Object.entries(pathItem)) {
    if (!methods.has(method)) {
      continue;
    }

    if (Array.isArray(operation.tags)) {
      operation.tags = operation.tags.map((tag) => {
        const alias = TAG_ALIASES.get(tag);
        if (!alias) {
          console.warn(`Unmapped OpenAPI tag: ${tag}`);
          return tag;
        }
        return alias;
      });
    }

    const parameters = [];
    const seen = new Set();

    for (const parameter of [...pathParameters, ...(operation.parameters ?? [])]) {
      const key = `${parameter.in}:${parameter.name}`;

      if (seen.has(key)) {
        continue;
      }

      seen.add(key);
      parameters.push(parameter);
    }

    for (const match of path.matchAll(/\{([^}]+)\}/g)) {
      const name = match[1];

      if (!seen.has(`path:${name}`)) {
        parameters.push({ in: 'path', name, required: true, schema: { type: 'string' } });
        seen.add(`path:${name}`);
      }
    }

    if (parameters.length > 0) {
      operation.parameters = parameters;
    } else {
      delete operation.parameters;
    }

    for (const media of Object.values(operation.requestBody?.content ?? {})) {
      const schema = media?.schema;

      if (
        Array.isArray(schema?.oneOf) &&
        schema.oneOf.every((item) => typeof item?.$ref === 'string')
      ) {
        media.schema = { $ref: schema.oneOf[0].$ref };
      }
    }
  }

  if (pathParameters.length > 0) {
    delete pathItem.parameters;
  }
}

writeFileSync(output, JSON.stringify(document));
