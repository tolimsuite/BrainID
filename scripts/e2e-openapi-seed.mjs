#!/usr/bin/env node
import { execFileSync } from 'node:child_process';
import { FIXTURE } from './e2e-openapi-fixture.mjs';

const PG_CONTAINER = process.env.BRAINID_E2E_PG_CONTAINER || 'brainid-local-middleware-postgres-1';
const PG_USER = process.env.BRAINID_E2E_PG_USER || 'brainid';
const PG_DB = process.env.BRAINID_E2E_PG_DB || 'brainid';
const REDIS_CONTAINER = process.env.BRAINID_E2E_REDIS_CONTAINER || 'brainid-local-middleware-redis-1';
const REDIS_DB = process.env.BRAINID_E2E_REDIS_DB || '9';
const cleanup = process.argv.includes('--cleanup');

function sqlString(value) {
  return "'" + String(value).replaceAll("'", "''") + "'";
}

function runSql(sql) {
  execFileSync(
    'docker',
    ['exec', '-i', PG_CONTAINER, 'psql', '-v', 'ON_ERROR_STOP=1', '-q', '-U', PG_USER, '-d', PG_DB],
    { input: sql, stdio: ['pipe', 'inherit', 'inherit'] },
  );
}

function redisCli(args) {
  return execFileSync('docker', ['exec', REDIS_CONTAINER, 'redis-cli', '-n', REDIS_DB, ...args], {
    encoding: 'utf8',
    stdio: ['ignore', 'pipe', 'inherit'],
  });
}

function clearFixtureTokens() {
  const marker = FIXTURE.appId.replace(/_app$/, '') + '_';
  const lua = [
    "for _, k in ipairs(redis.call('KEYS', '*')) do",
    "  local del = string.find(k, ARGV[1], 1, true)",
    "  if not del and string.find(k, 'brainid:openapi:access_token:', 1, true) then",
    "    local v = redis.call('GET', k)",
    "    del = v and string.find(v, ARGV[1], 1, true)",
    "  end",
    "  if del then redis.call('DEL', k) end",
    "end",
    "return 1",
  ].join('\n');
  execFileSync('docker', ['exec', REDIS_CONTAINER, 'redis-cli', '-n', REDIS_DB, 'EVAL', lua, '0', marker], {
    stdio: ['ignore', 'ignore', 'inherit'],
  });
}

const userPrefix = FIXTURE.appId.replace(/_app$/, '') + '_';
const cleanupSql = [
  'BEGIN;',
  'DELETE FROM brainid_app_account WHERE app_id IN (SELECT id_ FROM brainid_app WHERE code_::text LIKE ' + sqlString(userPrefix + '%') + ' OR client_id::text LIKE ' + sqlString(userPrefix + '%') + ') OR user_id IN (SELECT id_ FROM brainid_user WHERE username_::text LIKE ' + sqlString(userPrefix + '%') + ');',
  'DELETE FROM brainid_user_group_member WHERE user_id IN (SELECT id_ FROM brainid_user WHERE username_::text LIKE ' + sqlString(userPrefix + '%') + ');',
  'DELETE FROM brainid_organization_member WHERE user_id IN (SELECT id_ FROM brainid_user WHERE username_::text LIKE ' + sqlString(userPrefix + '%') + ') OR org_id IN (SELECT id_ FROM brainid_organization WHERE code_::text LIKE ' + sqlString(userPrefix + '%') + ');',
  'DELETE FROM brainid_user_detail WHERE user_id IN (SELECT id_ FROM brainid_user WHERE username_::text LIKE ' + sqlString(userPrefix + '%') + ');',
  'DELETE FROM brainid_user WHERE username_::text LIKE ' + sqlString(userPrefix + '%') + ';',
  'DELETE FROM brainid_organization WHERE code_::text LIKE ' + sqlString(userPrefix + '%') + ';',
  'DELETE FROM brainid_app WHERE id_ LIKE ' + sqlString(userPrefix + '%') + ' OR code_::text LIKE ' + sqlString(userPrefix + '%') + ' OR client_id::text LIKE ' + sqlString(userPrefix + '%') + ';',
  'COMMIT;',
  '',
].join('\n');

if (cleanup) {
  runSql(cleanupSql);
  clearFixtureTokens();
  console.log('removed OpenAPI E2E fixture');
  process.exit(0);
}

const now = 'timestamp \'2026-01-01 00:00:00\'';
const scopes = JSON.stringify(FIXTURE.scopes);
const apps = [
  {
    id: FIXTURE.appId,
    name: FIXTURE.appName,
    code: FIXTURE.appCode,
    clientId: FIXTURE.clientId,
    clientSecret: FIXTURE.clientSecret,
    enabled: true,
    scopes: FIXTURE.scopes,
    organizationIds: [FIXTURE.orgId],
  },
  {
    id: FIXTURE.readonlyAppId,
    name: 'RT OpenAPI E2E Readonly App',
    code: 'rt_openapi_e2e_ro_app',
    clientId: FIXTURE.readonlyClientId,
    clientSecret: FIXTURE.readonlyClientSecret,
    enabled: true,
    scopes: FIXTURE.readonlyScopes,
    organizationIds: [FIXTURE.orgId],
  },
  {
    id: FIXTURE.disabledAppId,
    name: 'RT OpenAPI E2E Disabled App',
    code: 'rt_openapi_e2e_disabled_app',
    clientId: FIXTURE.disabledClientId,
    clientSecret: FIXTURE.disabledClientSecret,
    enabled: false,
    scopes: FIXTURE.scopes,
    organizationIds: [FIXTURE.orgId],
  },
  {
    id: FIXTURE.noOrgAppId,
    name: 'RT OpenAPI E2E No-Org App',
    code: 'rt_openapi_e2e_noorg_app',
    clientId: FIXTURE.noOrgClientId,
    clientSecret: FIXTURE.noOrgClientSecret,
    enabled: true,
    scopes: FIXTURE.scopes,
    organizationIds: [],
  },
];
const orgs = [
  {
    id: FIXTURE.orgId,
    name: FIXTURE.orgName,
    code: FIXTURE.orgCode,
    parentId: 'root',
    path: '/root/' + FIXTURE.orgId,
    displayPath: '/BrainID/' + FIXTURE.orgName,
    externalId: FIXTURE.orgExternalId,
    leaf: false,
    order: 9000,
  },
  {
    id: FIXTURE.childOrgId,
    name: FIXTURE.childOrgName,
    code: FIXTURE.childOrgCode,
    parentId: FIXTURE.orgId,
    path: '/root/' + FIXTURE.orgId + '/' + FIXTURE.childOrgId,
    displayPath: '/BrainID/' + FIXTURE.orgName + '/' + FIXTURE.childOrgName,
    externalId: FIXTURE.childOrgExternalId,
    leaf: true,
    order: 9001,
  },
  {
    id: FIXTURE.deletableOrgId,
    name: FIXTURE.deletableOrgName,
    code: FIXTURE.deletableOrgCode,
    parentId: FIXTURE.orgId,
    path: '/root/' + FIXTURE.orgId + '/' + FIXTURE.deletableOrgId,
    displayPath: '/BrainID/' + FIXTURE.orgName + '/' + FIXTURE.deletableOrgName,
    externalId: FIXTURE.deletableOrgExternalId,
    leaf: true,
    order: 9010,
  },
];
const users = [
  {
    id: FIXTURE.user1Id,
    username: FIXTURE.user1Username,
    email: FIXTURE.user1Email,
    phone: FIXTURE.user1Phone,
    fullName: 'RT OpenAPI E2E User One',
    externalId: FIXTURE.user1ExternalId,
    orgId: FIXTURE.orgId,
  },
  {
    id: FIXTURE.user2Id,
    username: FIXTURE.user2Username,
    email: FIXTURE.user2Email,
    phone: null,
    fullName: 'RT OpenAPI E2E User Two',
    externalId: null,
    orgId: FIXTURE.childOrgId,
  },
  {
    id: FIXTURE.outsideUserId,
    username: FIXTURE.outsideUsername,
    email: FIXTURE.outsideEmail,
    phone: null,
    fullName: 'RT OpenAPI E2E Outside',
    externalId: null,
    orgId: 'root',
  },
];

const sql = [
  cleanupSql,
  'BEGIN;',
  ...apps.map((app) => 'INSERT INTO brainid_app (id_, name_, code_, client_id, client_secret, protocol_, type_, template_, icon_, init_login_type, init_login_url, authorization_type, is_configured, is_enabled, create_by, create_time, update_by, update_time, remark_, is_deleted, open_api_scopes, open_api_organization_ids, logout_notification_url) VALUES (' + [
    sqlString(app.id), sqlString(app.name), sqlString(app.code),
    sqlString(app.clientId), sqlString(app.clientSecret), sqlString('OIDC'), sqlString('standard'),
    sqlString('OIDC'), 'NULL', 'NULL', 'NULL', sqlString('authorization'), 'true', app.enabled ? 'true' : 'false',
    sqlString('rt_openapi_e2e'), 'CURRENT_TIMESTAMP', sqlString('rt_openapi_e2e'), 'CURRENT_TIMESTAMP',
    sqlString('round15 openapi e2e fixture'), 'false', sqlString(JSON.stringify(app.scopes)), sqlString(JSON.stringify(app.organizationIds)), sqlString('http://127.0.0.1:1990/connect/logout'),
  ].join(', ') + ');'),
  ...orgs.map((org) => 'INSERT INTO brainid_organization (id_, name_, code_, type_, parent_id, path_, display_path, external_id, data_origin, is_leaf, is_enabled, order_, create_by, create_time, update_by, update_time, is_deleted) VALUES (' + [
    sqlString(org.id), sqlString(org.name), sqlString(org.code), sqlString('department'), sqlString(org.parentId),
    sqlString(org.path), sqlString(org.displayPath), sqlString(org.externalId), sqlString('input'),
    org.leaf ? 'true' : 'false', 'true', String(org.order), sqlString('rt_openapi_e2e'), 'CURRENT_TIMESTAMP',
    sqlString('rt_openapi_e2e'), 'CURRENT_TIMESTAMP', 'false',
  ].join(', ') + ');'),
  ...users.map((user) => 'INSERT INTO brainid_user (id_, username_, password_, email_, phone_, phone_area_code, full_name, nick_name, avatar_, data_origin, email_verified, phone_verified, external_id, expire_date, status_, auth_total, last_update_password_time, create_by, create_time, update_by, update_time, remark_, is_deleted, user_type) VALUES (' + [
    sqlString(user.id), sqlString(user.username), sqlString('rt_openapi_e2e_password_placeholder'),
    sqlString(user.email), user.phone === null ? 'NULL' : sqlString(user.phone), user.phone === null ? 'NULL' : sqlString('86'),
    sqlString(user.fullName), sqlString('rtopenapie2e'), 'NULL', sqlString('input'),
    'true', user.phone === null ? 'false' : 'true',
    user.externalId === null ? 'NULL' : sqlString(user.externalId), sqlString('2116-12-31'), sqlString('enabled'), '0',
    'timestamp \'2026-01-01 00:00:00\'', sqlString('rt_openapi_e2e'), 'timestamp \'2026-01-01 00:00:00\'',
    sqlString('rt_openapi_e2e'), 'timestamp \'2026-01-02 00:00:00\'', sqlString('openapi e2e fixture'), 'false', sqlString('user'),
  ].join(', ') + ');'),
  'INSERT INTO brainid_user_detail (id_, user_id, id_type, id_card, website_, address_, create_by, create_time, update_by, update_time, is_deleted) VALUES (' + [
    sqlString(FIXTURE.user1DetailId), sqlString(FIXTURE.user1Id), sqlString('id_card'), sqlString('RT-OAPI-E2E-ID'),
    sqlString('https://e2e.example.test'), sqlString('RT OpenAPI E2E Street 1'), sqlString('rt_openapi_e2e'),
    'timestamp \'2026-01-01 00:00:00\'', sqlString('rt_openapi_e2e'), 'timestamp \'2026-01-01 00:00:00\'', 'false',
  ].join(', ') + ');',
  ...users.map((user, index) => 'INSERT INTO brainid_organization_member (id_, org_id, user_id, create_by, create_time, update_by, update_time, is_deleted) VALUES (' + [
    sqlString('rt_openapi_e2e_member' + (index + 1)), sqlString(user.orgId), sqlString(user.id),
    sqlString('rt_openapi_e2e'), 'CURRENT_TIMESTAMP', sqlString('rt_openapi_e2e'), 'CURRENT_TIMESTAMP', 'false',
  ].join(', ') + ');'),
  'COMMIT;',
  '',
].join('\n');

runSql(sql);
clearFixtureTokens();
console.log('seeded OpenAPI E2E fixture app=' + FIXTURE.appCode + ' client=' + FIXTURE.clientId + ' org=' + FIXTURE.orgCode);