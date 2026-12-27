#!/usr/bin/env node
import { execFileSync, spawn } from 'node:child_process';
import crypto from 'node:crypto';
import fs from 'node:fs';
import http from 'node:http';
import { fileURLToPath } from 'node:url';

const ROOT = fileURLToPath(new URL('..', import.meta.url));
const DB_CONTAINER = process.env.BRAINID_E2E_POSTGRES_CONTAINER || 'brainid-local-middleware-postgres-1';
const REDIS_CONTAINER = process.env.BRAINID_E2E_REDIS_CONTAINER || 'brainid-local-middleware-redis-1';
const REDIS_DB = process.env.BRAINID_E2E_IDP_SYNC_REDIS_DB || '10';
const PORT = Number(process.env.BRAINID_E2E_IDP_SYNC_PORT || '1897');
const BASE = 'http://127.0.0.1:' + PORT;
const API = '/apis/brainid.tolim.cn/v1';
const CHANNEL = 'brainid-identity-source-event';
const SOURCE_ID = 'fd0f10a0-0000-4000-8000-0000000000a1';
const ROOT_ID = 'fd0f10a0-0000-4000-8000-0000000000b1';
const SOURCE_CODE = 'gapidpsyncfeishu0000000000000001';
const VERIFY_TOKEN = 'e2e-verify-token';
const ENCRYPT_KEY = 'e2e-encrypt-key';
const DEBUG = Boolean(process.env.BRAINID_E2E_IDP_SYNC_DEBUG);
const AUTH_BASE = (process.env.BRAINID_E2E_AUTH_URL || process.env.BRAINID_SERVER_AUTHPUBLICBASEURL || 'http://localhost:1990').replace(/\/+$/, '');
const SESSION_COOKIE = '__Secure-Session-Cookie-44wiygwj';
const CSRF_COOKIE = '__Host-Csrf-Cookie-9gw1t3s3';
let mgtRedirectBackup = null;

function psql(sql) {
  return execFileSync('docker', ['exec', '-i', DB_CONTAINER, 'psql', '-U', 'brainid', '-d', 'brainid', '-v', 'ON_ERROR_STOP=1', '-At', '-F', '|'], { input: sql, encoding: 'utf8' }).trim();
}
function rows(sql) {
  const out = psql(sql);
  if (!out) return [];
  return out.split('\n').map((line) => line.split('|'));
}
function scalar(sql) {
  const result = rows(sql);
  return result.length ? result[0][0] : null;
}
function redis(...args) {
  return execFileSync('docker', ['exec', REDIS_CONTAINER, 'redis-cli', '-n', String(REDIS_DB), '--raw', ...args], { encoding: 'utf8' }).trim();
}
function wait(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}
async function waitFor(name, predicate, timeoutMs, intervalMs) {
  const deadline = Date.now() + (timeoutMs || 30000);
  while (Date.now() < deadline) {
    const value = await predicate();
    if (value) return value;
    await wait(intervalMs || 200);
  }
  throw new Error('timeout waiting for ' + name);
}
function check(name, condition, detail) {
  if (!condition) throw new Error('check failed: ' + name + (detail === undefined ? '' : ' :: ' + detail));
  console.log('  ok - ' + name);
}
function sq(value) { return '$$' + value + '$$'; }

function cleanup() {
  const source = sq(SOURCE_ID);
  const root = sq(ROOT_ID);
  const sql = [
    'DELETE FROM brainid_app_access_policy WHERE subject_id IN (SELECT id_ FROM brainid_user WHERE identity_source_id = ' + source + ') OR subject_id IN (SELECT id_ FROM brainid_organization WHERE identity_source_id = ' + source + ' OR id_ = ' + root + ')',
    'DELETE FROM brainid_organization_member WHERE user_id IN (SELECT id_ FROM brainid_user WHERE identity_source_id = ' + source + ') OR org_id IN (SELECT id_ FROM brainid_organization WHERE identity_source_id = ' + source + ' OR id_ = ' + root + ')',
    'DELETE FROM brainid_user_group_member WHERE user_id IN (SELECT id_ FROM brainid_user WHERE identity_source_id = ' + source + ')',
    'DELETE FROM brainid_user_detail WHERE user_id IN (SELECT id_ FROM brainid_user WHERE identity_source_id = ' + source + ')',
    'DELETE FROM brainid_identity_source_sync_record WHERE sync_history_id IN (SELECT id_ FROM brainid_identity_source_sync_history WHERE identity_source_id = ' + source + ')',
    'DELETE FROM brainid_identity_source_event_record WHERE identity_source_id = ' + source,
    'DELETE FROM brainid_identity_source_sync_history WHERE identity_source_id = ' + source,
    'DELETE FROM brainid_user WHERE identity_source_id = ' + source + ' OR username_ IN ($$fs_u1$$, $$fs_u2$$, $$fs_u3$$, $$fs_u4$$, $$fs_u5$$)',
    'DELETE FROM brainid_organization WHERE identity_source_id = ' + source + ' OR id_ = ' + root,
    'DELETE FROM brainid_identity_source WHERE id_ = ' + source,
    'DELETE FROM brainid_audit WHERE target_::text LIKE $$%Gap IDP Sync E2E%$$ OR event_param::text LIKE $$%fd0f10a0-0000-4000-8000-0000000000a1%$$',
  ].join(';') + ';';
  psql(sql);
  redis('DEL', 'brainid:lock:keys:' + SOURCE_ID);
  const replayKeys = execFileSync('docker', ['exec', REDIS_CONTAINER, 'redis-cli', '-n', String(REDIS_DB), '--raw', '--scan', '--pattern', 'brainid:identity_source:webhook:feishu:*'], { encoding: 'utf8' }).split(/\r?\n/).map((line) => line.trim()).filter(Boolean);
  if (replayKeys.length > 0) {
    execFileSync('docker', ['exec', REDIS_CONTAINER, 'redis-cli', '-n', String(REDIS_DB), 'DEL', ...replayKeys], { stdio: ['ignore', 'ignore', 'inherit'] });
  }
}
async function cleanupAuditDocuments() {
  const elasticsearch = process.env.BRAINID_E2E_ELASTICSEARCH_URL || 'http://localhost:9200';
  try {
    const response = await fetch(elasticsearch + '/brainid-audit-*/_delete_by_query?refresh=true', {
      method: 'POST',
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ query: { match_phrase: { 'targets.name': 'Gap IDP Sync E2E' } } }),
    });
    await response.text();
  } catch (error) {
    if (DEBUG) console.error('elasticsearch cleanup failed: ' + error.message);
  }
}

function seed() {
  const basic = JSON.stringify({ appId: 'e2e-app', appSecret: 'e2e-secret', encryptKey: ENCRYPT_KEY, verificationToken: VERIFY_TOKEN });
  const strategy = JSON.stringify({ organization: { targetId: ROOT_ID }, user: { defaultPassword: 'E2ePassw0rd!', enabled: true, emailNotify: false } });
  const job = JSON.stringify({ mode: 'timed', dayOfWeek: ['always'], value: '03:30:00' });
  const sql = [
    'INSERT INTO brainid_identity_source (id_, name_, code_, provider_, basic_config, strategy_config, job_config, is_enabled, is_configured, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES (' + [sq(SOURCE_ID), sq('Gap IDP Sync E2E'), sq(SOURCE_CODE), sq('feishu'), sq(basic) + '::json', sq(strategy) + '::json', sq(job) + '::json', 'TRUE', 'TRUE', sq('e2e'), 'CURRENT_TIMESTAMP', sq('e2e'), 'CURRENT_TIMESTAMP', sq('gap-idp-sync e2e'), 'FALSE'].join(', ') + ')',
    'INSERT INTO brainid_organization (id_, name_, code_, type_, parent_id, path_, display_path, external_id, data_origin, identity_source_id, order_, is_leaf, is_enabled, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES (' + [sq(ROOT_ID), sq('Gap IDP Root'), sq('gap_idp_sync_e2e_root'), sq('department'), sq('root'), sq('/root/' + ROOT_ID), sq('/BrainID/Gap IDP Root'), sq('0'), sq('feishu'), sq(SOURCE_ID), '1', 'TRUE', 'TRUE', sq('e2e'), 'CURRENT_TIMESTAMP', sq('e2e'), 'CURRENT_TIMESTAMP', 'NULL', 'FALSE'].join(', ') + ')',
  ].join(';') + ';';
  psql(sql);
}

let providerState = null;
function emptyProviderState() {
  return { depts: new Map(), extraDepts: new Map(), usersByDept: new Map(), allUsers: new Map(), requests: [] };
}
function addDept(state, id, parentId, name, children, order) {
  state.depts.set(id, { id, parentId, name, children: children || [], order: order || '1' });
}
function addExtraDept(state, id, parentId, name, order) {
  state.extraDepts.set(id, { id, parentId, name, children: [], order: order || '1' });
}
function addUser(state, user) {
  state.allUsers.set(user.user_id, user);
  for (const departmentId of user.department_ids) {
    if (!state.usersByDept.has(departmentId)) state.usersByDept.set(departmentId, []);
    state.usersByDept.get(departmentId).push(user);
  }
}
function makeUser(userId, name, mobile, email, departmentIds) {
  const user = { user_id: userId, name, nickname: name, mobile, department_ids: departmentIds, status: { is_activated: true } };
  if (email) user.email = email;
  return user;
}
function setProviderPhase(phase) {
  const state = emptyProviderState();
  if (phase === 'initial') {
    addDept(state, '0', null, 'Root', ['d1', 'd2'], '1');
    addDept(state, 'd1', '0', 'Engineering', ['d11'], '1');
    addDept(state, 'd2', '0', 'Sales', [], '2');
    addDept(state, 'd11', 'd1', 'Platform', [], '1');
    addUser(state, makeUser('fs_u1', 'Ada', '13800138000', 'ada@example.com', ['d1']));
    addUser(state, makeUser('fs_u2', 'Bob', '13900139000', 'bob@example.com', ['d2']));
    addUser(state, makeUser('fs_u3', 'Cara', '13600136000', 'cara@example.com', ['d11']));
    addUser(state, makeUser('fs_u4', 'Dan', '13500135000', null, ['0']));
  } else if (phase === 'updated') {
    addDept(state, '0', null, 'Root', ['d1'], '1');
    addDept(state, 'd1', '0', 'Platform Eng', ['d11'], '1');
    addDept(state, 'd11', 'd1', 'Platform', [], '1');
    addUser(state, makeUser('fs_u1', 'Ada Lovelace', '13800138000', 'ada@example.com', ['d11']));
    addUser(state, makeUser('fs_u3', 'Cara', '13600136000', 'cara@example.com', ['d11']));
  } else {
    throw new Error('unknown provider phase ' + phase);
  }
  providerState = state;
}
function findProviderDept(id) {
  return providerState.depts.get(id) || providerState.extraDepts.get(id);
}
function deptItem(dept) {
  return { open_department_id: dept.id, parent_department_id: dept.parentId, name: dept.name, order: dept.order };
}
function readBody(request) {
  return new Promise((resolve) => {
    const chunks = [];
    request.on('data', (chunk) => chunks.push(chunk));
    request.on('end', () => resolve(Buffer.concat(chunks).toString('utf8')));
  });
}
function sendJson(response, status, body) {
  response.writeHead(status, { 'content-type': 'application/json' });
  response.end(JSON.stringify(body));
}
const providerServer = http.createServer(async (request, response) => {
  try {
    const url = new URL(request.url, 'http://127.0.0.1');
    const pathname = url.pathname;
    providerState.requests.push(request.method + ' ' + pathname);
    if (request.method === 'POST' && pathname === '/open-apis/auth/v3/tenant_access_token/internal') {
      await readBody(request);
      sendJson(response, 200, { code: 0, msg: 'ok', tenant_access_token: 'e2e-tenant-token', expire: 7200 });
      return;
    }
    if (request.method !== 'GET') {
      sendJson(response, 404, { code: 404, msg: 'not found' });
      return;
    }
    const departmentPrefix = '/open-apis/contact/v3/departments/';
    if (pathname.startsWith(departmentPrefix)) {
      const rest = pathname.slice(departmentPrefix.length);
      const parts = rest.split('/');
      const department = findProviderDept(decodeURIComponent(parts[0]));
      if (!department) {
        sendJson(response, 200, { code: 10003, msg: 'department not found' });
        return;
      }
      if (parts.length === 2 && parts[1] === 'children') {
        const items = department.children.map((id) => deptItem(findProviderDept(id)));
        sendJson(response, 200, { code: 0, msg: 'ok', data: { has_more: false, items } });
        return;
      }
      if (parts.length === 1) {
        sendJson(response, 200, { code: 0, msg: 'ok', data: { department: deptItem(department) } });
        return;
      }
    }
    if (pathname === '/open-apis/contact/v3/users/find_by_department') {
      const departmentId = url.searchParams.get('department_id') || '';
      const items = providerState.usersByDept.get(departmentId) || [];
      sendJson(response, 200, { code: 0, msg: 'ok', data: { has_more: false, items } });
      return;
    }
    const userPrefix = '/open-apis/contact/v3/users/';
    if (pathname.startsWith(userPrefix)) {
      const userId = decodeURIComponent(pathname.slice(userPrefix.length));
      const user = providerState.allUsers.get(userId);
      if (!user) {
        sendJson(response, 200, { code: 10003, msg: 'user not found' });
        return;
      }
      sendJson(response, 200, { code: 0, msg: 'ok', data: { user } });
      return;
    }
    sendJson(response, 404, { code: 404, msg: 'not found' });
  } catch (error) {
    sendJson(response, 500, { code: 500, msg: String(error && error.message ? error.message : error) });
  }
});

function encryptFeishu(plaintext) {
  const key = crypto.createHash('sha256').update(ENCRYPT_KEY).digest();
  const iv = crypto.randomBytes(16);
  const cipher = crypto.createCipheriv('aes-256-cbc', key, iv);
  cipher.setAutoPadding(false);
  let data = Buffer.from(plaintext, 'utf8');
  const padding = 16 - (data.length % 16);
  data = Buffer.concat([data, Buffer.alloc(padding, padding)]);
  const encrypted = Buffer.concat([cipher.update(data), cipher.final()]);
  return Buffer.concat([iv, encrypted]).toString('base64');
}

async function sendEvent(plaintext) {
  const response = await fetch(BASE + API + '/synchronizer/event_receive/' + SOURCE_CODE, {
    method: 'POST',
    headers: { 'content-type': 'application/json', accept: 'application/json' },
    body: JSON.stringify({ encrypt: encryptFeishu(plaintext) }),
  });
  const text = await response.text();
  let body = null;
  try { body = JSON.parse(text); } catch { body = null; }
  return { status: response.status, body, text };
}
async function waitForCheck(name, predicate, timeoutMs = 10000, intervalMs = 100) {
  const deadline = Date.now() + timeoutMs;
  while (Date.now() < deadline) {
    if (await predicate()) {
      check(name, true);
      return;
    }
    await wait(intervalMs);
  }
  check(name, false, 'timed out waiting for condition');
}

function eventBody(type, object) {
  return JSON.stringify({ token: VERIFY_TOKEN, header: { event_type: type, event_id: 'e2e-' + crypto.randomUUID() }, event: { object } });
}

function encryptPassword(password, secretBase64) {
  const key = Buffer.from(secretBase64, 'base64');
  const iv = crypto.randomBytes(12);
  const cipher = crypto.createCipheriv('aes-256-gcm', key, iv);
  const ciphertext = Buffer.concat([cipher.update(password, 'utf8'), cipher.final()]);
  const tag = cipher.getAuthTag();
  return Buffer.concat([iv, ciphertext, tag]).toString('base64');
}

function patchMgtRedirectUri() {
  const appId = scalar("SELECT id_ FROM brainid_app WHERE code_ = 'mgt' AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1");
  if (!appId) throw new Error('first-party mgt application not found for IDP sync E2E login');
  const configRow = rows("SELECT id_, redirect_uris FROM brainid_app_oidc_config WHERE app_id = " + sq(appId) + " AND (is_deleted IS NULL OR is_deleted = FALSE) LIMIT 1")[0];
  if (!configRow) throw new Error('mgt oidc config not found for IDP sync E2E login');
  const [configId, rawUris] = configRow;
  const uris = JSON.parse(rawUris);
  const callback = BASE + '/login/oauth2/code/mgt';
  if (!uris.includes(callback)) {
    mgtRedirectBackup = { configId, rawUris };
    uris.push(callback);
    psql('UPDATE brainid_app_oidc_config SET redirect_uris = ' + sq(JSON.stringify(uris)) + ' WHERE id_ = ' + sq(configId));
  }
}

function restoreMgtRedirectUri() {
  if (!mgtRedirectBackup) return;
  psql('UPDATE brainid_app_oidc_config SET redirect_uris = ' + sq(mgtRedirectBackup.rawUris) + ' WHERE id_ = ' + sq(mgtRedirectBackup.configId));
  mgtRedirectBackup = null;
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

async function seedAdminSession() {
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
  const start = await go(BASE, '/oauth2/authorization/mgt');
  if (start.status !== 302 || !start.headers.get('location')) throw new Error('mgt authorization start failed: ' + start.status);
  let res = await go(AUTH_BASE, start.headers.get('location'));
  if (res.status === 302 && new URL(res.headers.get('location'), AUTH_BASE).pathname === '/login') {
    const secretResponse = await go(AUTH_BASE, `${API}/public_secret?type=login`, { headers: { accept: 'application/json' } });
    const secretBody = await secretResponse.json();
    const secret = secretBody?.result?.secret;
    if (typeof secret !== 'string') throw new Error('idp sync login public_secret failed');
    const form = new URLSearchParams({ username, password: encryptPassword(password, secret), 'remember-me': 'false' });
    const login = await go(AUTH_BASE, `${API}/login`, {
      method: 'POST',
      headers: { 'content-type': 'application/x-www-form-urlencoded', accept: 'application/json' },
      body: form.toString(),
    });
    if (login.status !== 200) throw new Error('idp sync login failed: ' + login.status);
    const loginBody = await login.json();
    if (loginBody?.success !== true) throw new Error('idp sync login rejected: ' + JSON.stringify(loginBody));
    const cont = await go(AUTH_BASE, `${API}/login/continue`);
    if (cont.status !== 302 || !cont.headers.get('location')) throw new Error('idp sync login continue failed: ' + cont.status);
    res = await go(AUTH_BASE, cont.headers.get('location'));
  }
  if (res.status !== 302 || !res.headers.get('location')) throw new Error('mgt authorize grant failed: ' + res.status);
  const callback = await go(BASE, res.headers.get('location'));
  if (callback.status !== 302) throw new Error('mgt callback failed: ' + callback.status);
  const sessionCookie = jar.get(SESSION_COOKIE) || '';
  const csrf = jar.get(CSRF_COOKIE) || '';
  if (!sessionCookie || !csrf) throw new Error('idp sync login did not establish mgt session cookies');
  return { sessionCookie, csrf };
}

function authHeaders(session, csrf) {
  return {
    Cookie: `${SESSION_COOKIE}=${session.sessionCookie}; ${CSRF_COOKIE}=${csrf}`,
    'brainid-csrf': csrf,
  };
}

async function syncHttp(session, csrf) {
  const response = await fetch(BASE + API + '/identity_source/sync/execute/' + SOURCE_ID, {
    method: 'POST',
    headers: { accept: 'application/json', ...authHeaders(session, csrf) },
  });
  const text = await response.text();
  let body = null;
  try { body = JSON.parse(text); } catch {}
  return { status: response.status, body, text };
}

function manualSuccessCount() {
  return Number(scalar('SELECT COUNT(*) FROM brainid_identity_source_sync_history WHERE identity_source_id = ' + sq(SOURCE_ID) + ' AND trigger_type = $$manual$$ AND status_ = $$success$$'));
}
function jobSuccessCount() {
  return Number(scalar('SELECT COUNT(*) FROM brainid_identity_source_sync_history WHERE identity_source_id = ' + sq(SOURCE_ID) + ' AND trigger_type = $$job$$ AND status_ = $$success$$'));
}
function activeOrgNames() {
  return rows('SELECT name_ FROM brainid_organization WHERE identity_source_id = ' + sq(SOURCE_ID) + ' AND (is_deleted IS NULL OR is_deleted = FALSE)').map((row) => row[0]).sort();
}
function activeUsernames() {
  return rows('SELECT username_ FROM brainid_user WHERE identity_source_id = ' + sq(SOURCE_ID) + ' AND (is_deleted IS NULL OR is_deleted = FALSE)').map((row) => row[0]).sort();
}
function assertSorted(actual, expected, name) {
  check(name, JSON.stringify(actual) === JSON.stringify([...expected].sort()), JSON.stringify(actual));
}

async function main() {
  let child = null;
  let logs = '';
  await new Promise((resolve) => providerServer.listen(0, '127.0.0.1', resolve));
  const providerPort = providerServer.address().port;
  const providerOrigin = 'http://127.0.0.1:' + providerPort;
  try {
    await cleanupAuditDocuments();
    cleanup();
    seed();
    setProviderPhase('initial');
    const binary = ROOT + '/target/debug/brainid-mgt';
    if (!fs.existsSync(binary)) throw new Error('missing ' + binary + '; run cargo build -p brainid-mgt first');
    const env = { ...process.env };
    for (const key of Object.keys(env)) if (key.startsWith('BRAINID_RABBITMQ_')) delete env[key];
    Object.assign(env, {
      PORT: String(PORT),
      BRAINID_SERVER_MGTPUBLICBASEURL: BASE,
      BRAINID_SERVER_AUTHPUBLICBASEURL: AUTH_BASE,
      BRAINID_SERVER_AUTHINTERNALBASEURL: process.env.BRAINID_SERVER_AUTHINTERNALBASEURL || AUTH_BASE,
      BRAINID_SERVER_UCPUBLICBASEURL: process.env.BRAINID_SERVER_UCPUBLICBASEURL || 'http://localhost:1989',
      BRAINID_SERVER_OPENAPIPUBLICBASEURL: process.env.BRAINID_SERVER_OPENAPIPUBLICBASEURL || 'http://localhost:1988',
      BRAINID_AUTH_MGT_CLIENT_SECRET: process.env.BRAINID_AUTH_MGT_CLIENT_SECRET || 'changemechangeme',
      BRAINID_SESSION_COOKIE_DOMAIN: '',
      BRAINID_REDIS_DATABASE: String(REDIS_DB),
      BRAINID_IDENTITY_SOURCE_FEISHU_BASE_URL: providerOrigin,
      BRAINID_IDENTITY_SOURCE_DINGTALK_BASE_URL: providerOrigin,
      BRAINID_SESSION_COOKIE_SECURE: 'false',
      BRAINID_SESSION_COOKIE_SAME_SITE: 'lax',
    });
    child = spawn(binary, [], { env, stdio: ['ignore', 'pipe', 'pipe'] });
    child.stdout.on('data', (chunk) => { logs += chunk.toString(); if (DEBUG) process.stderr.write(chunk); });
    child.stderr.on('data', (chunk) => { logs += chunk.toString(); if (DEBUG) process.stderr.write(chunk); });
    await waitFor('mgt health', async () => {
      try { const response = await fetch(BASE + '/actuator/health'); return response.status === 200; } catch { return false; }
    }, 30000, 200);
    console.log('mgt is healthy on ' + BASE);
    await waitFor('redis listener', async () => {
      const output = redis('PUBSUB', 'NUMSUB', CHANNEL).split('\n');
      const count = Number(output.length > 1 ? output[1] : '0');
      return count >= 1;
    }, 15000, 200);
    console.log('redis event listener is subscribed');
    patchMgtRedirectUri();
    const session = await seedAdminSession();
    const csrf = session.csrf;
    const first = await syncHttp(session, csrf);
    check('sync execute returns 200', first.status === 200, first.status + ' ' + first.text);
    check('sync execute returns success', Boolean(first.body && first.body.success), first.text);
    await waitFor('initial manual sync', async () => manualSuccessCount() >= 2, 30000, 200);
    console.log('initial directory sync completed');
    assertSorted(activeOrgNames(), ['Engineering', 'Gap IDP Root', 'Platform', 'Sales'], 'organizations created from provider tree');
    assertSorted(activeUsernames(), ['fs_u1', 'fs_u2', 'fs_u3', 'fs_u4'], 'users synced from provider tree');
    const rootRow = rows('SELECT external_id, is_leaf FROM brainid_organization WHERE id_ = ' + sq(ROOT_ID))[0];
    check('root organization maps to provider root and is not a leaf', rootRow[0] === '0' && rootRow[1] === 'f', JSON.stringify(rootRow));
    const d1Row = rows("SELECT parent_id, path_ FROM brainid_organization WHERE external_id = $$d1$$ AND identity_source_id = " + sq(SOURCE_ID))[0];
    check('child department is nested under the target organization', d1Row[0] === ROOT_ID && d1Row[1].includes(ROOT_ID), JSON.stringify(d1Row));
    const userRow = rows("SELECT full_name, data_origin, email_verified, phone_verified FROM brainid_user WHERE username_ = $$fs_u1$$ AND identity_source_id = " + sq(SOURCE_ID))[0];
    check('synced user fields follow provider data', userRow[0] === 'Ada' && userRow[1] === 'feishu' && userRow[2] === 't' && userRow[3] === 't', JSON.stringify(userRow));
    const membershipPairs = rows('SELECT u.username_, o.external_id FROM brainid_organization_member om JOIN brainid_user u ON u.id_ = om.user_id JOIN brainid_organization o ON o.id_ = om.org_id WHERE u.identity_source_id = ' + sq(SOURCE_ID) + ' AND (om.is_deleted IS NULL OR om.is_deleted = FALSE)').map((row) => row[0] + '->' + row[1]).sort();
    assertSorted(membershipPairs, ['fs_u1->d1', 'fs_u2->d2', 'fs_u3->d11', 'fs_u4->0'], 'organization memberships match provider departments');
    const initialUserHistory = Number(scalar('SELECT COUNT(*) FROM brainid_identity_source_sync_history WHERE identity_source_id = ' + sq(SOURCE_ID) + ' AND trigger_type = $$manual$$ AND object_type = $$user$$ AND created_count = 4 AND updated_count = 0 AND deleted_count = 0 AND skipped_count = 0 AND status_ = $$success$$'));
    check('user sync history counts are recorded', initialUserHistory >= 1, String(initialUserHistory));
    const initialOrgHistory = Number(scalar('SELECT COUNT(*) FROM brainid_identity_source_sync_history WHERE identity_source_id = ' + sq(SOURCE_ID) + ' AND trigger_type = $$manual$$ AND object_type = $$organization$$ AND created_count = 3 AND updated_count = 1 AND deleted_count = 0 AND skipped_count = 0 AND status_ = $$success$$'));
    check('organization sync history counts are recorded', initialOrgHistory >= 1, String(initialOrgHistory));
    const recordCount = Number(scalar('SELECT COUNT(*) FROM brainid_identity_source_sync_record r JOIN brainid_identity_source_sync_history h ON h.id_ = r.sync_history_id WHERE h.identity_source_id = ' + sq(SOURCE_ID) + ' AND (r.is_deleted IS NULL OR r.is_deleted = FALSE)'));
    check('sync records are written', recordCount >= 8, String(recordCount));
    check('sync lock is released after the run', redis('EXISTS', 'brainid:lock:keys:' + SOURCE_ID) === '0');
    check('provider endpoints were called', providerState.requests.some((line) => line.includes('tenant_access_token')) && providerState.requests.some((line) => line.includes('departments')), providerState.requests.join(', '));
    setProviderPhase('updated');
    const second = await syncHttp(session, csrf);
    check('second sync execute returns 200', second.status === 200 && Boolean(second.body && second.body.success), second.text);
    await waitFor('second manual sync', async () => manualSuccessCount() >= 4, 30000, 200);
    console.log('second directory sync completed');
    assertSorted(activeOrgNames(), ['Gap IDP Root', 'Platform', 'Platform Eng'], 'renamed and removed departments applied');
    assertSorted(activeUsernames(), ['fs_u1', 'fs_u3'], 'removed users applied');
    check('removed department is soft deleted', scalar('SELECT is_deleted FROM brainid_organization WHERE external_id = $$d2$$ AND identity_source_id = ' + sq(SOURCE_ID)) === 't');
    check('removed users are soft deleted', scalar('SELECT is_deleted FROM brainid_user WHERE username_ = $$fs_u2$$ AND identity_source_id = ' + sq(SOURCE_ID)) === 't' && scalar('SELECT is_deleted FROM brainid_user WHERE username_ = $$fs_u4$$ AND identity_source_id = ' + sq(SOURCE_ID)) === 't');
    const movedMembership = scalar('SELECT o.external_id FROM brainid_organization_member om JOIN brainid_user u ON u.id_ = om.user_id JOIN brainid_organization o ON o.id_ = om.org_id WHERE u.username_ = $$fs_u1$$ AND u.identity_source_id = ' + sq(SOURCE_ID) + ' AND (om.is_deleted IS NULL OR om.is_deleted = FALSE)');
    check('membership moved to the new department', movedMembership === 'd11', String(movedMembership));
    const updatedUserHistory = Number(scalar('SELECT COUNT(*) FROM brainid_identity_source_sync_history WHERE identity_source_id = ' + sq(SOURCE_ID) + ' AND trigger_type = $$manual$$ AND object_type = $$user$$ AND created_count = 0 AND updated_count = 1 AND deleted_count = 2 AND skipped_count = 1 AND status_ = $$success$$'));
    check('user update/delete history counts are recorded', updatedUserHistory >= 1, String(updatedUserHistory));
    const updatedOrgHistory = Number(scalar('SELECT COUNT(*) FROM brainid_identity_source_sync_history WHERE identity_source_id = ' + sq(SOURCE_ID) + ' AND trigger_type = $$manual$$ AND object_type = $$organization$$ AND created_count = 0 AND updated_count = 2 AND deleted_count = 1 AND skipped_count = 0 AND status_ = $$success$$'));
    check('organization update/delete history counts are recorded', updatedOrgHistory >= 1, String(updatedOrgHistory));
    const verification = await sendEvent(JSON.stringify({ token: VERIFY_TOKEN, type: 'url_verification', challenge: 'ch-e2e' }));
    check('feishu url verification returns challenge', verification.status === 200 && verification.body && verification.body.challenge === 'ch-e2e', verification.text);
    const invalidToken = await sendEvent(JSON.stringify({ token: 'wrong-token', type: 'url_verification', challenge: 'x' }));
    check('feishu invalid token is rejected', invalidToken.status === 401, invalidToken.status + ' ' + invalidToken.text);
    const unknownSource = await fetch(BASE + API + '/synchronizer/event_receive/unknown-code', { method: 'POST', headers: { 'content-type': 'application/json' }, body: '{}' });
    check('unknown identity source code returns 404', unknownSource.status === 404, String(unknownSource.status));
    addUser(providerState, makeUser('fs_u5', 'Eve', '13700137000', 'eve@example.com', ['d11']));
    const created = await sendEvent(eventBody('contact.user.created_v3', { user_id: 'fs_u5' }));
    check('user add event returns 200', created.status === 200, created.status + ' ' + created.text);
    await waitForCheck('user add event creates the user', () => scalar('SELECT full_name FROM brainid_user WHERE username_ = $$fs_u5$$ AND identity_source_id = ' + sq(SOURCE_ID) + ' AND (is_deleted IS NULL OR is_deleted = FALSE)') === 'Eve');
    providerState.allUsers.get('fs_u5').name = 'Eve Updated';
    providerState.allUsers.get('fs_u5').nickname = 'Eve Updated';
    const modified = await sendEvent(eventBody('contact.user.updated_v3', { user_id: 'fs_u5' }));
    check('user modify event returns 200', modified.status === 200, modified.status + ' ' + modified.text);
    await waitForCheck('user modify event updates the user', () => scalar('SELECT full_name FROM brainid_user WHERE username_ = $$fs_u5$$ AND identity_source_id = ' + sq(SOURCE_ID) + ' AND (is_deleted IS NULL OR is_deleted = FALSE)') === 'Eve Updated');
    addExtraDept(providerState, 'd9', '0', 'Research', '2');
    const deptCreated = await sendEvent(eventBody('contact.department.created_v3', { open_department_id: 'd9' }));
    check('department create event returns 200', deptCreated.status === 200, deptCreated.status + ' ' + deptCreated.text);
    await waitForCheck('department create event creates the organization', () => scalar('SELECT name_ FROM brainid_organization WHERE external_id = $$d9$$ AND identity_source_id = ' + sq(SOURCE_ID) + ' AND (is_deleted IS NULL OR is_deleted = FALSE)') === 'Research');
    providerState.extraDepts.get('d9').name = 'Research Lab';
    const deptModified = await sendEvent(eventBody('contact.department.updated_v3', { open_department_id: 'd9' }));
    check('department modify event returns 200', deptModified.status === 200, deptModified.status + ' ' + deptModified.text);
    await waitForCheck('department modify event updates the organization', () => scalar('SELECT name_ FROM brainid_organization WHERE external_id = $$d9$$ AND identity_source_id = ' + sq(SOURCE_ID) + ' AND (is_deleted IS NULL OR is_deleted = FALSE)') === 'Research Lab');
    const d9Id = scalar('SELECT id_ FROM brainid_organization WHERE external_id = $$d9$$ AND identity_source_id = ' + sq(SOURCE_ID));
    psql("INSERT INTO brainid_app_access_policy (id_, app_id, subject_id, subject_type, is_enabled, create_by, update_by, is_deleted, create_time, update_time) VALUES ('fd0f10a0-0000-4000-8000-0000000000c1', 'fd0f10a0-0000-4000-8000-0000000000c2', " + sq(d9Id) + ", 'ORGANIZATION', TRUE, 'e2e', 'e2e', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)");
    const deptRemoved = await sendEvent(eventBody('contact.department.deleted_v3', { open_department_id: 'd9' }));
    check('department remove event returns 200', deptRemoved.status === 200, deptRemoved.status + ' ' + deptRemoved.text);
    await waitForCheck('department remove event soft deletes the organization', () => scalar('SELECT is_deleted FROM brainid_organization WHERE id_ = ' + sq(d9Id)) === 't');
    await waitForCheck('department remove event cleans access policies', () => scalar('SELECT is_deleted FROM brainid_app_access_policy WHERE id_ = $$fd0f10a0-0000-4000-8000-0000000000c1$$') === 't');
    const u1Id = scalar('SELECT id_ FROM brainid_user WHERE username_ = $$fs_u1$$ AND identity_source_id = ' + sq(SOURCE_ID));
    psql("INSERT INTO brainid_user_group_member (id_, group_id, user_id, create_by, update_by, is_deleted, create_time, update_time) VALUES ('fd0f10a0-0000-4000-8000-0000000000c3', 'fd0f10a0-0000-4000-8000-0000000000c4', " + sq(u1Id) + ", 'e2e', 'e2e', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP); INSERT INTO brainid_app_access_policy (id_, app_id, subject_id, subject_type, is_enabled, create_by, update_by, is_deleted, create_time, update_time) VALUES ('fd0f10a0-0000-4000-8000-0000000000c5', 'fd0f10a0-0000-4000-8000-0000000000c2', " + sq(u1Id) + ", 'USER', TRUE, 'e2e', 'e2e', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)");
    const userRemoved = await sendEvent(eventBody('contact.user.deleted_v3', { user_id: 'fs_u1' }));
    check('user remove event returns 200', userRemoved.status === 200, userRemoved.status + ' ' + userRemoved.text);
    await waitForCheck('user remove event soft deletes the user', () => scalar('SELECT is_deleted FROM brainid_user WHERE id_ = ' + sq(u1Id)) === 't');
    await waitForCheck('user remove event cleans group memberships', () => scalar('SELECT is_deleted FROM brainid_user_group_member WHERE id_ = $$fd0f10a0-0000-4000-8000-0000000000c3$$') === 't');
    check('user access policies are left intact', scalar('SELECT is_deleted FROM brainid_app_access_policy WHERE id_ = $$fd0f10a0-0000-4000-8000-0000000000c5$$') === 'f');
    await waitForCheck('user remove event cleans organization memberships', () => Number(scalar('SELECT COUNT(*) FROM brainid_organization_member WHERE user_id = ' + sq(u1Id) + ' AND (is_deleted IS NULL OR is_deleted = FALSE)')) === 0);
    await waitForCheck('event records are written', () => Number(scalar('SELECT COUNT(*) FROM brainid_identity_source_event_record WHERE identity_source_id = ' + sq(SOURCE_ID) + ' AND (is_deleted IS NULL OR is_deleted = FALSE)')) >= 6);
    const beforeLock = manualSuccessCount();
    redis('SET', 'brainid:lock:keys:' + SOURCE_ID, 'e2e-other-holder', 'EX', '5');
    redis('PUBLISH', CHANNEL, JSON.stringify({ id: SOURCE_ID, identitySourceEventType: 'SYNC' }));
    await wait(800);
    check('held redis lock skips manual sync', manualSuccessCount() === beforeLock, String(manualSuccessCount()) + ' vs ' + String(beforeLock));
    redis('DEL', 'brainid:lock:keys:' + SOURCE_ID);
    redis('PUBLISH', CHANNEL, JSON.stringify({ id: SOURCE_ID, identitySourceEventType: 'SYNC' }));
    await waitFor('manual sync after lock release', async () => manualSuccessCount() >= beforeLock + 2, 30000, 200);
    check('redis lock removed after manual sync', redis('EXISTS', 'brainid:lock:keys:' + SOURCE_ID) === '0');
    const next = new Date();
    next.setSeconds(5, 0);
    if (next.getTime() <= Date.now() + 10000) next.setMinutes(next.getMinutes() + 1);
    const pad = (value) => String(value).padStart(2, '0');
    const cronValue = pad(next.getHours()) + ':' + pad(next.getMinutes()) + ':05';
    const job = JSON.stringify({ mode: 'timed', dayOfWeek: ['always'], value: cronValue });
    psql('UPDATE brainid_identity_source SET job_config = ' + sq(job) + '::json WHERE id_ = ' + sq(SOURCE_ID));
    redis('PUBLISH', CHANNEL, JSON.stringify({ id: SOURCE_ID, identitySourceEventType: 'REGISTER' }));
    console.log('waiting for cron schedule at ' + cronValue + ' ...');
    await waitFor('scheduled job sync', async () => jobSuccessCount() >= 2, 90000, 500);
    check('cron job created sync history with trigger job', jobSuccessCount() >= 2, String(jobSuccessCount()));
    check('redis lock removed after scheduled sync', redis('EXISTS', 'brainid:lock:keys:' + SOURCE_ID) === '0');
    console.log('ALL IDP SYNC E2E CHECKS PASSED');
  } catch (error) {
    if (logs) console.error(logs.slice(-12000));
    throw error;
  } finally {
    if (child) { child.kill('SIGTERM'); await wait(300); if (!child.killed) child.kill('SIGKILL'); }
    try { restoreMgtRedirectUri(); } catch (error) { console.error('mgt redirect restore failed: ' + error.message); }
    try { cleanup(); } catch (error) { console.error('cleanup failed: ' + error.message); }
    await cleanupAuditDocuments();
    providerServer.close();
  }
}

main().catch((error) => { console.error(error && error.stack ? error.stack : error); process.exit(1); });
