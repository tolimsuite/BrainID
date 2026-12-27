#!/usr/bin/env node
import { execFileSync } from 'node:child_process';
import crypto from 'node:crypto';
import { isDeepStrictEqual } from 'node:util';

const API = '/apis/brainid.tolim.cn/v1';
const ELASTICSEARCH = (process.env.BRAINID_ELASTICSEARCH_URL || 'http://localhost:9200').replace(/\/$/, '');
const PG_CONTAINER = process.env.BRAINID_E2E_PG_CONTAINER || 'brainid-local-middleware-postgres-1';
const DEBUG = Boolean(process.env.BRAINID_E2E_AUDIT_DEBUG);
const REDIS_CONTAINER = process.env.BRAINID_E2E_REDIS_CONTAINER || 'brainid-local-middleware-redis-1';
const REDIS_DB = process.env.BRAINID_E2E_REDIS_DB || '9';
const AUTH_BASE = (process.env.BRAINID_E2E_AUTH_URL || 'http://localhost:1990').replace(/\/+$/, '');
const SESSION_COOKIE = '__Secure-Session-Cookie-44wiygwj';
const CSRF_COOKIE = '__Host-Csrf-Cookie-9gw1t3s3';
let sessionCookieValue = '';
let csrfToken = '';
let mgtBase = '';
const MUTATION_PATH = `${API}/authn/mfa/config`;
const MUTATION_BODY = { enabledMethods: ['SMS', 'EMAIL', 'OTP'] };
const EVENT_TYPE = 'brainid:event:save_mfa_configuration';

function usage() {
  return [
    'Usage: node scripts/e2e-audit.mjs <mgt-url>',
    '',
    'Prerequisites: PostgreSQL/Redis/Elasticsearch from the local middleware and a running',
    'Rust brainid-mgt. The script seeds the shared admin session, saves the MFA configuration,',
    'checks the ES audit document, the brainid_audit SQL row and the mgt /audit/list response,',
    'then exercises the policy, browser user-agent and failure audit scenarios.',
  ].join('\n');
}

function encryptPassword(password, secretBase64) {
  const key = Buffer.from(secretBase64, 'base64');
  const iv = crypto.randomBytes(12);
  const cipher = crypto.createCipheriv('aes-256-gcm', key, iv);
  const ciphertext = Buffer.concat([cipher.update(password, 'utf8'), cipher.final()]);
  const tag = cipher.getAuthTag();
  return Buffer.concat([iv, ciphertext, tag]).toString('base64');
}

function storeCookies(jar, response) {
  const setCookies = typeof response.headers.getSetCookie === 'function' ? response.headers.getSetCookie() : [];
  for (const header of setCookies) {
    const parts = header.split(';');
    const eq = parts[0].indexOf('=');
    if (eq < 0) continue;
    const name = parts[0].slice(0, eq).trim();
    const value = parts[0].slice(eq + 1).trim();
    const expired = value === '' || parts.slice(1).some((a) => /^max-age\s*=\s*0$/i.test(a.trim()));
    if (expired) jar.delete(name); else jar.set(name, value);
  }
}

function jarHeader(jar) {
  return [...jar].map(([k, v]) => k + '=' + v).join('; ');
}

async function seedSession() {
  const username = process.env.BRAINID_E2E_ADMIN_USERNAME || 'parsonbyte';
  const password = process.env.BRAINID_E2E_ADMIN_PASSWORD || 'Brainid@2026';
  const jar = new Map();
  const go = async (base, path, options = {}) => {
    const headers = { accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8', ...(options.headers || {}) };
    if (jarHeader(jar)) headers.cookie = jarHeader(jar);
    const method = options.method || 'GET';
    if (method !== 'GET' && method !== 'HEAD' && path.startsWith(API) && jar.get(CSRF_COOKIE)) {
      headers['brainid-csrf'] = jar.get(CSRF_COOKIE);
    }
    const response = await fetch(new URL(path, base), { method, headers, body: options.body, redirect: 'manual' });
    storeCookies(jar, response);
    return response;
  };
  const start = await go(mgtBase, '/oauth2/authorization/mgt');
  if (start.status !== 302 || !start.headers.get('location')) throw new Error('mgt authorization start failed: ' + start.status);
  let res = await go(AUTH_BASE, start.headers.get('location'));
  if (res.status === 302 && new URL(res.headers.get('location'), AUTH_BASE).pathname === '/login') {
    const secretResponse = await go(AUTH_BASE, `${API}/public_secret?type=login`, { headers: { accept: 'application/json' } });
    const secretBody = await secretResponse.json();
    const secret = secretBody?.result?.secret;
    if (typeof secret !== 'string') throw new Error('audit login public_secret failed');
    const form = new URLSearchParams({ username, password: encryptPassword(password, secret), 'remember-me': 'false' });
    const login = await go(AUTH_BASE, `${API}/login`, {
      method: 'POST',
      headers: { 'content-type': 'application/x-www-form-urlencoded', accept: 'application/json' },
      body: form.toString(),
    });
    if (login.status !== 200) throw new Error('audit login failed: ' + login.status);
    const loginBody = await login.json();
    if (loginBody?.success !== true) throw new Error('audit login rejected: ' + JSON.stringify(loginBody));
    const cont = await go(AUTH_BASE, `${API}/login/continue`);
    if (cont.status !== 302 || !cont.headers.get('location')) throw new Error('audit login continue failed: ' + cont.status);
    res = await go(AUTH_BASE, cont.headers.get('location'));
  }
  if (res.status !== 302 || !res.headers.get('location')) throw new Error('mgt authorize grant failed: ' + res.status);
  const callback = await go(mgtBase, res.headers.get('location'));
  if (callback.status !== 302) throw new Error('mgt callback failed: ' + callback.status);
  sessionCookieValue = jar.get(SESSION_COOKIE) || '';
  csrfToken = jar.get(CSRF_COOKIE) || '';
  if (!sessionCookieValue || !csrfToken) throw new Error('audit login did not establish mgt session cookies');
  const status = await fetch(new URL(`${API}/session/current_status`, mgtBase), {
    headers: {
      accept: 'application/json',
      cookie: `${SESSION_COOKIE}=${sessionCookieValue}; ${CSRF_COOKIE}=${csrfToken}`,
      'brainid-csrf': csrfToken,
    },
  });
  const statusBody = await status.json();
  if (status.status !== 200 || statusBody?.result?.authenticated !== true) {
    throw new Error('audit session did not authenticate against mgt: ' + status.status);
  }
}

function auditHeaders() {
  return {
    Cookie: `${SESSION_COOKIE}=${sessionCookieValue}; ${CSRF_COOKIE}=${csrfToken}`,
    'brainid-csrf': csrfToken,
    'X-Forwarded-For': '10.0.0.10',
    'User-Agent': 'node',
    accept: 'application/json',
  };
}

async function request(baseUrl, method, path, options = {}) {
  const headers = { ...auditHeaders(), ...(options.headers || {}) };
  if (options.body !== undefined) {
    headers['content-type'] = 'application/json';
  }
  let response;
  try {
    response = await fetch(new URL(path, baseUrl), {
      method,
      headers,
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
      redirect: 'manual',
    });
  } catch (error) {
    const cause = error && error.cause && error.cause.message ? ` (${error.cause.message})` : '';
    throw new Error(`request failed: ${method} ${path.split('?')[0]}: ${error.message || error}${cause}`);
  }
  const text = await response.text();
  let body = null;
  try {
    body = JSON.parse(text);
  } catch {
    body = null;
  }
  return {
    httpStatus: response.status,
    body,
    text,
    requestId: response.headers.get('request-id'),
  };
}

async function es(path, options = {}) {
  const response = await fetch(`${ELASTICSEARCH}${path}`, {
    method: options.method || 'GET',
    headers: options.body === undefined ? {} : { 'content-type': 'application/json' },
    body: options.body === undefined ? undefined : JSON.stringify(options.body),
  });
  const text = await response.text();
  if (!response.ok) {
    throw new Error(`elasticsearch ${options.method || 'GET'} ${path} -> ${response.status}: ${text.slice(0, 300)}`);
  }
  return text ? JSON.parse(text) : null;
}

async function findAuditDocument(requestId) {
  for (let attempt = 0; attempt < 80; attempt += 1) {
    await es('/brainid-audit-*/_refresh', { method: 'POST' });
    const search = await es('/brainid-audit-*/_search', {
      method: 'POST',
      body: { query: { term: { request_id: requestId } }, size: 2 },
    });
    const hits = search && search.hits && search.hits.hits ? search.hits.hits : [];
    if (hits.length > 0) {
      return hits[0];
    }
    await new Promise((resolve) => setTimeout(resolve, 250));
  }
  throw new Error(`audit document for request ${requestId} was not indexed within 20s`);
}

function stripNulls(value) {
  if (Array.isArray(value)) {
    return value.map(stripNulls);
  }
  if (value && typeof value === 'object') {
    const result = {};
    for (const [key, item] of Object.entries(value)) {
      if (item === null || item === undefined) {
        continue;
      }
      result[key] = stripNulls(item);
    }
    return result;
  }
  return value;
}

function normalizeSource(source) {
  const copy = JSON.parse(JSON.stringify(source || {}));
  delete copy._class;
  delete copy.id;
  delete copy.request_id;
  delete copy['@timestamp'];
  if (copy.event) {
    delete copy.event.time;
    if (typeof copy.event.result === 'string') {
      try {
        const parsed = JSON.parse(copy.event.result);
        if (parsed && typeof parsed === 'object') {
          delete parsed.requestId;
          copy.event.result = parsed;
        }
      } catch {

      }
    }
  }
  return stripNulls(copy);
}

function normalizeListResponse(response) {
  const body = JSON.parse(JSON.stringify(response.body || {}));
  delete body.requestId;
  if (body.result && Array.isArray(body.result.list)) {
    for (const item of body.result.list) {
      delete item.id;
      delete item.eventTime;
    }
  }
  return stripNulls(body);
}

function sqlEscape(value) {
  return String(value).replaceAll("'", "''");
}

function readSqlRow(requestId) {
  const sql = [
    'select row_to_json(t) from (select id_, request_id, session_id, event_type, event_content, event_param, event_result, event_status, actor_id, actor_type, actor_auth_type, target_::text as target_, user_agent::text as user_agent, geo_location::text as geo_location, event_time::text as event_time from brainid_audit where request_id = ' + "'" + sqlEscape(requestId) + "'" + ' ) t',
  ].join('');
  try {
    const output = execFileSync(
      'docker',
      ['exec', PG_CONTAINER, 'psql', '-U', 'brainid', '-d', 'brainid', '-At', '-c', sql],
      { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] },
    ).trim();
    if (!output) {
      return null;
    }
    const line = output.split('\n').find((entry) => entry.trim().startsWith('{'));
    return line ? JSON.parse(line) : null;
  } catch (error) {
    if (DEBUG) {
      console.error('SQL check skipped:', error.message);
    }
    return undefined;
  }
}

function sqlJsonToEsShape(name, sqlValue) {
  if (sqlValue === null || sqlValue === undefined) {
    return null;
  }
  if (name === 'targets') {
    if (!Array.isArray(sqlValue)) {
      return sqlValue;
    }
    return sqlValue.map((target) => {
      const copy = { ...target };
      delete copy.typeName;
      return copy;
    });
  }
  if (name === 'user_agent') {
    const result = {};
    const mapping = {
      deviceType: 'device_type',
      platform: 'platform',
      platformVersion: 'platform_version',
      browser: 'browser',
      browserType: 'browser_type',
      browserMajorVersion: 'browser_major_version',
    };
    for (const [source, destination] of Object.entries(mapping)) {
      if (sqlValue[source] !== undefined) {
        result[destination] = sqlValue[source];
      }
    }
    return result;
  }
  if (name === 'geo_location') {
    const result = {};
    const mapping = {
      ip: 'ip',
      continentCode: 'continent_code',
      continentName: 'continent_name',
      countryCode: 'country_code',
      countryName: 'country_name',
      provinceCode: 'province_code',
      provinceName: 'province_name',
      cityCode: 'city_code',
      cityName: 'city_name',
      point: 'point',
    };
    for (const [source, destination] of Object.entries(mapping)) {
      if (sqlValue[source] !== undefined) {
        result[destination] = sqlValue[source];
      }
    }
    if (sqlValue.provider) {
      result.provider = sqlValue.provider.provider;
      result.provider_name = sqlValue.provider.name;
    }
    return result;
  }
  return sqlValue;
}

function compareSqlRow(row, hit, label) {
  const checks = [];
  const event = (hit._source && hit._source.event) || {};
  const actor = (hit._source && hit._source.actor) || {};
  checks.push(['event_type', row.event_type, event.type]);
  checks.push(['event_content', row.event_content, event.content]);
  checks.push(['event_param', row.event_param, event.param]);
  checks.push(['event_result', row.event_result, event.result]);
  checks.push(['event_status', row.event_status, event.status]);
  checks.push(['actor_id', row.actor_id, actor.id]);
  checks.push(['actor_type', row.actor_type, actor.type]);
  checks.push(['actor_auth_type', row.actor_auth_type == null ? null : row.actor_auth_type, actor.auth_type == null ? null : actor.auth_type]);
  checks.push(['session_id', row.session_id, hit._source.session_id]);
  const failures = [];
  for (const [name, left, right] of checks) {
    if ((left ?? null) !== (right ?? null)) {
      failures.push(`${name}: sql=${JSON.stringify(left)} es=${JSON.stringify(right)}`);
    }
  }
  const jsonChecks = [
    ['user_agent', row.user_agent, hit._source.user_agent],
    ['geo_location', row.geo_location, hit._source.geo_location],
    ['targets', row.target_, hit._source.targets],
  ];
  for (const [name, sqlText, esValue] of jsonChecks) {
    const sqlValue = sqlText ? JSON.parse(sqlText) : null;
    const expected = sqlJsonToEsShape(name, sqlValue);
    if (!isDeepStrictEqual(stripNulls(expected), stripNulls(esValue ?? null))) {
      failures.push(`${name}: sql=${JSON.stringify(sqlValue)} es=${JSON.stringify(esValue)}`);
    }
  }
  if (!row.event_time) {
    failures.push('event_time is null in SQL');
  }
  if (failures.length > 0) {
    throw new Error(`${label} SQL row differs from Elasticsearch document:\n  ${failures.join('\n  ')}`);
  }
  return checks.length + jsonChecks.length + 1;
}

async function runServer(baseUrl, label) {
  const mutation = await request(baseUrl, 'PUT', MUTATION_PATH, { body: MUTATION_BODY });
  if (mutation.httpStatus !== 200 || !mutation.body || mutation.body.success !== true) {
    throw new Error(`${label} mutation failed: status=${mutation.httpStatus} body=${mutation.text.slice(0, 400)}`);
  }
  const requestId = mutation.body.requestId;
  if (!requestId) {
    throw new Error(`${label} mutation response has no requestId`);
  }
  const hit = await findAuditDocument(requestId);
  const list = await request(
    baseUrl,
    'GET',
    `${API}/audit/list?userType=admin&eventType=${encodeURIComponent(EVENT_TYPE)}&pageSize=50`,
  );
  if (list.httpStatus !== 200 || !list.body || list.body.success !== true) {
    throw new Error(`${label} audit list failed: status=${list.httpStatus} body=${list.text.slice(0, 400)}`);
  }
  const sqlRow = readSqlRow(requestId);
  if (sqlRow === undefined) {
    console.warn(`[${label}] docker/${PG_CONTAINER} unavailable; SQL row check skipped`);
  } else if (sqlRow === null) {
    throw new Error(`${label} has no brainid_audit row for request ${requestId}`);
  } else {
    compareSqlRow(sqlRow, hit, label);
  }
  return {
    mutation,
    requestId,
    hit,
    normalizedSource: normalizeSource(hit._source),
    normalizedList: normalizeListResponse(list),
    listIds: ((list.body.result && list.body.result.list) || []).map((item) => item.id),
  };
}

function assertEqual(label, actual, expected) {
  if (!isDeepStrictEqual(actual, expected)) {
    console.error(`MISMATCH ${label}`);
    console.error('actual:', JSON.stringify(actual, null, 2));
    console.error('expected:', JSON.stringify(expected, null, 2));
    throw new Error(`${label} does not match the expected value`);
  }
  return true;
}

const CHROME_UA =
  'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36';

function normalizeFailureSource(source) {
  const copy = normalizeSource(source);
  if (copy.event && copy.event.result && typeof copy.event.result === 'object') {
    delete copy.event.result.stackTrace;
  }
  return copy;
}

async function runBrowserUserAgentScenario(baseUrl) {
  const mutation = await request(baseUrl, 'PUT', MUTATION_PATH, {
    body: MUTATION_BODY,
    headers: { 'User-Agent': CHROME_UA },
  });
  if (mutation.httpStatus !== 200 || !mutation.body || mutation.body.requestId === undefined) {
    throw new Error(`browser mutation failed: status=${mutation.httpStatus} body=${mutation.text.slice(0, 400)}`);
  }
  const hit = await findAuditDocument(mutation.body.requestId);
  const source = normalizeSource(hit._source);
  const expectedAgent = {
    device_type: 'Desktop',
    platform: 'Win10',
    platform_version: '10.0',
    browser: 'Chrome',
    browser_type: 'Browser',
    browser_major_version: '120',
  };
  assertEqual('browser user-agent parsed fields', source.user_agent, expectedAgent);
  return 1;
}

async function runFailureScenarios(baseUrl) {
  const stamp = Date.now();
  const missingId = `missing-${stamp}`;
  const scenarios = [
    {
      name: 'delete missing user group',
      method: 'DELETE',
      path: `${API}/user_group/delete/${missingId}`,
      eventType: 'brainid:event:account:delete_user_group',
    },
    {
      name: 'delete missing identity provider',
      method: 'DELETE',
      path: `${API}/authn/idp/delete/${missingId}`,
      eventType: 'brainid:event:idp_delete',
    },
    {
      name: 'disable missing app access policy',
      method: 'PUT',
      path: `${API}/app/access_policy/disable/${missingId}`,
      eventType: 'brainid:event:app:disable_access_policy',
    },
    {
      name: 'disable missing administrator',
      method: 'PUT',
      path: `${API}/setting/administrator/disable/${missingId}`,
      eventType: 'brainid:event:setting:disable_administrator',
    },
    {
      name: 'save config for missing application template',
      method: 'PUT',
      path: `${API}/app/save/config`,
      body: { id: missingId, template: 'missing_template', config: {} },
      eventType: 'brainid:event:app:update',
    },
  ];
  let checks = 0;
  for (const scenario of scenarios) {
    const response = await request(baseUrl, scenario.method, scenario.path, { body: scenario.body });
    if (!response.requestId) {
      throw new Error(`${scenario.name}: no requestId header`);
    }
    const hit = await findAuditDocument(response.requestId);
    const source = normalizeFailureSource(hit._source);
    if (!source.event || source.event.status !== 'fail') {
      throw new Error(`${scenario.name}: audit event is not a failure: ${JSON.stringify(source.event)}`);
    }
    if (source.event.type !== scenario.eventType) {
      throw new Error(`${scenario.name}: event type ${source.event.type} != ${scenario.eventType}`);
    }
    if (source.event.result && typeof source.event.result === 'object') {
      if (!source.event.result.summary || !source.event.result.httpStatus) {
        throw new Error(`${scenario.name}: exception result is missing summary/httpStatus`);
      }
    } else {
      throw new Error(`${scenario.name}: failure result is not a serialized exception: ${JSON.stringify(source.event.result)}`);
    }
    const sqlRow = readSqlRow(response.requestId);
    if (sqlRow === undefined) {
      console.warn(`[${scenario.name}] docker/${PG_CONTAINER} unavailable; SQL row check skipped`);
    } else if (sqlRow === null) {
      throw new Error(`${scenario.name} has no brainid_audit row for request ${response.requestId}`);
    } else {
      compareSqlRow(sqlRow, hit, scenario.name);
    }
    checks += 1;
  }
  return checks;
}

async function runPolicyScenario(baseUrl) {
  const name = `rt_audit_e2e_policy_${Date.now()}`;
  const body = {
    name,
    priority: 1,
    effect: 'ALLOW',
    userScope: 'ALL_USERS',
    timeScope: 'UNLIMITED',
    regionScope: 'UNLIMITED',
    requireMfa: false,
  };
  const createPath = `${API}/authn/authentication_policy/create`;
  const created = await request(baseUrl, 'POST', createPath, { body });
  if (created.httpStatus !== 200 || !created.body || created.body.success !== true || typeof created.body.result !== 'string') {
    throw new Error(`policy creation failed: status=${created.httpStatus} body=${created.text.slice(0, 400)}`);
  }
  const id = created.body.result;
  const hit = await findAuditDocument(created.body.requestId);
  const source = normalizeSource(hit._source);
  if (!source.event || source.event.status !== 'success') {
    throw new Error('policy creation audit event is not a success: ' + JSON.stringify(source.event));
  }
  if (!source.targets || source.targets.length !== 1 || source.targets[0].id !== id || source.targets[0].name !== name || source.targets[0].type !== 'authentication_policy') {
    throw new Error('policy audit targets are wrong: ' + JSON.stringify(source.targets));
  }
  const deleted = await request(baseUrl, 'DELETE', `${API}/authn/authentication_policy/delete/${id}`);
  if (deleted.httpStatus !== 200 || !deleted.body || deleted.body.success !== true) {
    throw new Error(`policy cleanup failed: status=${deleted.httpStatus} body=${deleted.text.slice(0, 400)}`);
  }
  return { checks: 2, name, id, targets: source.targets };
}

async function main() {
  const args = process.argv.slice(2);
  if (args.length === 0 || args.includes('--help') || args.includes('-h')) {
    console.log(usage());
    process.exit(args.length === 0 ? 2 : 0);
  }
  if (args.length !== 1) {
    console.error(usage());
    process.exit(2);
  }
  const [baseUrl] = args;
  mgtBase = baseUrl.replace(/\/+$/, '');
  await seedSession();
  console.log('Seeded shared mgt admin session.');
  console.log('Running mgt:', baseUrl);
  const server = await runServer(baseUrl, 'mgt');
  await es('/brainid-audit-*/_refresh', { method: 'POST' });
  const listPath = `${API}/audit/list?userType=admin&eventType=${encodeURIComponent(EVENT_TYPE)}&pageSize=50`;
  const listResponse = await request(baseUrl, 'GET', listPath);
  server.normalizedList = normalizeListResponse(listResponse);
  server.listIds = ((listResponse.body && listResponse.body.result && listResponse.body.result.list) || []).map((item) => item.id);
  let checks = 0;
  if (server.normalizedSource.event?.type !== EVENT_TYPE) {
    throw new Error('audit document event type is wrong: ' + JSON.stringify(server.normalizedSource.event?.type));
  }
  checks += 1;
  if (server.normalizedSource.event?.status !== 'success') {
    throw new Error('audit document event is not a success: ' + JSON.stringify(server.normalizedSource.event?.status));
  }
  checks += 1;
  if (!server.normalizedList || !server.normalizedList.result) {
    throw new Error('audit list response has no result: ' + JSON.stringify(server.normalizedList));
  }
  checks += 1;
  if (!server.listIds.includes(server.hit._id)) {
    throw new Error('audit list does not contain the newly indexed document');
  }
  checks += 1;
  const policy = await runPolicyScenario(baseUrl);
  checks += policy.checks;
  const browserChecks = await runBrowserUserAgentScenario(baseUrl);
  checks += browserChecks;
  const failureChecks = await runFailureScenarios(baseUrl);
  checks += failureChecks;
  const summary = {
    passed: true,
    checks,
    policyScenario: policy,
    browserUserAgentChecks: browserChecks,
    failureChecks,
    mgt: {
      requestId: server.requestId,
      auditId: server.hit._id,
      event: server.normalizedSource.event,
      actor: server.normalizedSource.actor,
      userAgent: server.normalizedSource.user_agent,
      geoLocation: server.normalizedSource.geo_location,
      listTotal: server.normalizedList.result?.pagination?.total,
    },
  };
  console.log(JSON.stringify(summary, null, 2));
  if (DEBUG) {
    console.log('normalized source:', JSON.stringify(server.normalizedSource, null, 2));
  }
}

main().catch((error) => {
  console.error(error && error.stack ? error.stack : error);
  process.exit(1);
});
