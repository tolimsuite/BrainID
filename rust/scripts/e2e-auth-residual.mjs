#!/usr/bin/env node
// End-to-end verification for the auth login-chain audit listeners and concurrent session
// maximum enforcement. It runs the scenarios against a Java auth server and/or a Rust auth
// server, reads the brainid_audit SQL row and the Elasticsearch document by request id, and
// compares the normalized Java and Rust outcomes.
//
// Usage:
//   node rust/scripts/e2e-auth-residual.mjs <java-auth-url> <rust-auth-url>
//   BRAINID_E2E_SESSION_MAXIMUM=1 node rust/scripts/e2e-auth-residual.mjs <java-url> <rust-url>
//
// The optional session-maximum pass temporarily inserts/updates the single
// security.basic.session_maximum setting row and restores it afterwards. Do not run that pass
// while other agents depend on concurrent auth logins of the same users.
//
// Prerequisites: local PostgreSQL/Redis/Elasticsearch middleware (default container names),
// Java auth bootJar, Rust target/debug/brainid-auth. Uses a unique temporary brainid_user row
// cloned from the administrator password hash and removes it afterwards.

import { execFileSync } from 'node:child_process';
import crypto from 'node:crypto';
import { isDeepStrictEqual } from 'node:util';

const API = '/apis/brainid.tolim.cn/v1';
const CSRF_COOKIE = '__Host-Csrf-Cookie-9gw1t3s3';
const SESSION_COOKIE = '__Secure-Session-Cookie-44wiygwj';
const PG_CONTAINER = process.env.BRAINID_E2E_PG_CONTAINER || 'brainid-local-middleware-postgres-1';
const REDIS_CONTAINER = process.env.BRAINID_E2E_REDIS_CONTAINER || 'brainid-local-middleware-redis-1';
const REDIS_DB = process.env.BRAINID_E2E_REDIS_DB || '9';
const ELASTICSEARCH = (process.env.BRAINID_ELASTICSEARCH_URL || 'http://localhost:9200').replace(/\/$/, '');
const ADMIN_USERNAME = process.env.BRAINID_E2E_ADMIN_USERNAME || 'parsonbyte';
const PASSWORD = process.env.BRAINID_E2E_ADMIN_PASSWORD || 'Brainid@2026';
const SESSION_MAXIMUM = process.env.BRAINID_E2E_SESSION_MAXIMUM;

function usage() {
  return [
    'Usage: node rust/scripts/e2e-auth-residual.mjs <java-auth-url> <rust-auth-url>',
    '       BRAINID_E2E_SESSION_MAXIMUM=1 node rust/scripts/e2e-auth-residual.mjs <java-auth-url> <rust-auth-url>',
  ].join('\n');
}

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

function sql(statement) {
  return execFileSync(
    'docker',
    ['exec', PG_CONTAINER, 'psql', '-U', 'brainid', '-d', 'brainid', '-At', '-c', statement],
    { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] },
  ).trim();
}

function sqlEscape(value) {
  return String(value).replaceAll("'", "''");
}

function redisDel(key) {
  try {
    execFileSync(
      'docker',
      ['exec', REDIS_CONTAINER, 'redis-cli', '-n', REDIS_DB, 'DEL', key],
      { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] },
    );
  } catch (error) {
    console.warn(`redis cleanup skipped: ${error.message}`);
  }
}

/** AES-256-GCM wire format of CryptoFacade: base64(iv[12] || ciphertext || tag[16]). */
function encryptPassword(password, secretBase64) {
  const key = Buffer.from(secretBase64, 'base64');
  if (key.length !== 32) throw new Error('login secret is not a 256-bit key');
  const iv = crypto.randomBytes(12);
  const cipher = crypto.createCipheriv('aes-256-gcm', key, iv);
  const ciphertext = Buffer.concat([cipher.update(password, 'utf8'), cipher.final()]);
  return Buffer.concat([iv, ciphertext, cipher.getAuthTag()]).toString('base64');
}

class CookieJar {
  constructor() {
    this.cookies = new Map();
  }
  store(setCookieHeaders) {
    for (const header of setCookieHeaders) {
      const parts = header.split(';');
      const pair = parts[0];
      const equals = pair.indexOf('=');
      if (equals < 0) continue;
      const name = pair.slice(0, equals).trim();
      const value = pair.slice(equals + 1).trim();
      const attributes = parts.slice(1).map((attribute) => attribute.trim());
      const expired =
        value === '' ||
        attributes.some((attribute) => /^max-age\s*=\s*0$/i.test(attribute)) ||
        attributes.some((attribute) => /^expires\s*=.*1970/i.test(attribute));
      if (expired) this.cookies.delete(name);
      else this.cookies.set(name, value);
    }
  }
  header() {
    return [...this.cookies].map(([name, value]) => `${name}=${value}`).join('; ');
  }
  get(name) {
    return this.cookies.get(name);
  }
}

async function request(baseUrl, jar, method, path, { requestId, body, headers = {} } = {}) {
  const mergedHeaders = {
    accept: 'application/json, text/plain, */*',
    'x-requested-with': 'XMLHttpRequest',
    'user-agent': 'node',
    ...headers,
  };
  if (requestId) mergedHeaders['request-id'] = requestId;
  const cookieHeader = jar ? jar.header() : '';
  if (cookieHeader) mergedHeaders.cookie = cookieHeader;
  if (method !== 'GET' && method !== 'HEAD' && jar) {
    const csrf = jar.get(CSRF_COOKIE);
    if (csrf) mergedHeaders['brainid-csrf'] = csrf;
  }
  if (body !== undefined && !mergedHeaders['content-type']) {
    mergedHeaders['content-type'] = 'application/x-www-form-urlencoded';
  }
  const targetUrl = new URL(path, baseUrl);
  // Java TraceFilter reads request-id from the query parameter before the header; Rust
  // reads the header. Send both so both servers record the same trace id.
  if (requestId) targetUrl.searchParams.set('request-id', requestId);
  const response = await fetch(targetUrl, {
    method,
    headers: mergedHeaders,
    body,
    redirect: 'manual',
  });
  const setCookies = typeof response.headers.getSetCookie === 'function' ? response.headers.getSetCookie() : [];
  if (jar) jar.store(setCookies);
  const text = await response.text();
  let parsed = null;
  try {
    parsed = JSON.parse(text);
  } catch {
    parsed = null;
  }
  return { status: response.status, body: parsed, textPreview: text.slice(0, 200) };
}

function assert(condition, message) {
  if (!condition) throw new Error(message);
}

async function waitForSqlAudit(requestId) {
  for (let attempt = 0; attempt < 100; attempt += 1) {
    const statement =
      'select row_to_json(t)::text from (select request_id, session_id, event_type, event_content, event_param, event_result, event_status, actor_id, actor_type, actor_auth_type, target_::text as target_, user_agent::text as user_agent, geo_location::text as geo_location, event_time::text as event_time from brainid_audit where request_id = ' +
      "'" +
      sqlEscape(requestId) +
      "'" +
      ' order by create_time desc limit 1) t';
    const output = sql(statement);
    if (output) {
      const line = output.split('\n').find((entry) => entry.trim().startsWith('{'));
      if (line) return JSON.parse(line);
    }
    await sleep(200);
  }
  throw new Error(`no brainid_audit SQL row for request ${requestId}`);
}

async function es(path, options = {}) {
  const response = await fetch(`${ELASTICSEARCH}${path}`, {
    method: options.method || 'GET',
    headers: options.body === undefined ? {} : { 'content-type': 'application/json' },
    body: options.body === undefined ? undefined : JSON.stringify(options.body),
  });
  const text = await response.text();
  if (!response.ok) throw new Error(`elasticsearch ${options.method || 'GET'} ${path} -> ${response.status}: ${text.slice(0, 200)}`);
  return text ? JSON.parse(text) : null;
}

async function waitForEsAudit(requestId) {
  for (let attempt = 0; attempt < 100; attempt += 1) {
    await es('/brainid-audit-*/_refresh', { method: 'POST' });
    const search = await es('/brainid-audit-*/_search', {
      method: 'POST',
      body: { query: { term: { request_id: requestId } }, size: 2 },
    });
    const hits = search?.hits?.hits || [];
    if (hits.length > 0) return hits[0];
    await sleep(200);
  }
  throw new Error(`no Elasticsearch audit document for request ${requestId}`);
}

function normalizeContent(content) {
  if (typeof content !== 'string') return content;
  try {
    const parsed = JSON.parse(content);
    if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
      return Object.fromEntries(Object.entries(parsed).sort(([left], [right]) => left.localeCompare(right)));
    }
  } catch {
    // Plain text failure content.
  }
  return content;
}

function normalizeSqlRow(row) {
  let targets = null;
  try {
    targets = row.target_ ? JSON.parse(row.target_) : null;
  } catch {
    targets = row.target_;
  }
  return {
    event_type: row.event_type,
    event_status: row.event_status,
    event_content: normalizeContent(row.event_content),
    actor_id: row.actor_id,
    actor_type: row.actor_type,
    actor_auth_type: row.actor_auth_type,
    targets,
    has_session: Boolean(row.session_id),
    has_user_agent: Boolean(row.user_agent),
    geo_provider: row.geo_location ? JSON.parse(row.geo_location).provider ?? null : null,
  };
}

function normalizeEsSource(source) {
  return {
    event_type: source?.event?.type ?? null,
    event_status: source?.event?.status ?? null,
    event_content: normalizeContent(source?.event?.content ?? null),
    actor: source?.actor ?? null,
    targets: source?.targets ?? null,
  };
}

function parseRowJson(row) {
  const normalized = normalizeSqlRow(row);
  return normalized;
}

async function loginSuccess(baseUrl, username, password, requestId) {
  const jar = new CookieJar();
  const secretStep = await request(baseUrl, jar, 'GET', `${API}/public_secret?type=login`, {
    requestId: `${requestId}-secret`,
  });
  assert(secretStep.status === 200, `${requestId}: public_secret returned ${secretStep.status}`);
  const secret = secretStep.body?.result?.secret;
  assert(typeof secret === 'string', `${requestId}: public_secret missing secret`);
  const form = new URLSearchParams({
    username,
    password: encryptPassword(password, secret),
    'remember-me': 'false',
  });
  const login = await request(baseUrl, jar, 'POST', `${API}/login`, {
    requestId,
    headers: { 'content-type': 'application/x-www-form-urlencoded' },
    body: form.toString(),
  });
  assert(
    login.status === 200 && login.body?.success === true,
    `${requestId}: login failed with ${login.status} ${JSON.stringify(login.body)}`,
  );
  return jar;
}

async function runAuditChecks(label, baseUrl, username, password, stamp) {
  const checks = {};
  const loginRequest = `${label}-login-${stamp}`;
  const jar = await loginSuccess(baseUrl, username, password, loginRequest);
  const loginRow = await waitForSqlAudit(loginRequest);
  const loginEs = await waitForEsAudit(loginRequest);
  checks.login = { sql: normalizeSqlRow(loginRow), es: normalizeEsSource(loginEs._source) };
  assert(loginRow.event_type === 'brainid:event:login:uc', `${label}: login audit event_type ${loginRow.event_type}`);
  assert(loginRow.event_status === 'success', `${label}: login audit status ${loginRow.event_status}`);
  assert(loginEs._source?.event?.type === 'brainid:event:login:uc', `${label}: ES login event type mismatch`);

  const logoutRequest = `${label}-logout-${stamp}`;
  const logout = await request(baseUrl, jar, 'POST', `${API}/logout`, { requestId: logoutRequest });
  assert(logout.status === 200 && logout.body?.success === true, `${label}: logout failed with ${logout.status}`);
  const logoutRow = await waitForSqlAudit(logoutRequest);
  const logoutEs = await waitForEsAudit(logoutRequest);
  checks.logout = { sql: normalizeSqlRow(logoutRow), es: normalizeEsSource(logoutEs._source) };
  assert(logoutRow.event_type === 'brainid:event:logout:uc', `${label}: logout audit event_type ${logoutRow.event_type}`);
  assert(logoutRow.event_status === 'success', `${label}: logout audit status ${logoutRow.event_status}`);

  const failJar = new CookieJar();
  const failSecretStep = await request(baseUrl, failJar, 'GET', `${API}/public_secret?type=login`, {
    requestId: `${label}-fail-secret-${stamp}`,
  });
  const failSecret = failSecretStep.body?.result?.secret;
  assert(typeof failSecret === 'string', `${label}: failure public_secret missing secret`);
  const failRequest = `${label}-fail-${stamp}`;
  const failForm = new URLSearchParams({
    username,
    password: encryptPassword(`${password}-wrong`, failSecret),
    'remember-me': 'false',
  });
  const fail = await request(baseUrl, failJar, 'POST', `${API}/login`, {
    requestId: failRequest,
    headers: { 'content-type': 'application/x-www-form-urlencoded' },
    body: failForm.toString(),
  });
  assert(fail.status === 400 && fail.body?.status === 'EX000101', `${label}: wrong-password login returned ${fail.status} ${fail.body?.status}`);
  const failRow = await waitForSqlAudit(failRequest);
  const failEs = await waitForEsAudit(failRequest);
  checks.failure = { sql: normalizeSqlRow(failRow), es: normalizeEsSource(failEs._source) };
  assert(failRow.event_type === 'brainid:event:login:uc', `${label}: failure audit event_type ${failRow.event_type}`);
  assert(failRow.event_status === 'fail', `${label}: failure audit status ${failRow.event_status}`);
  assert(failRow.actor_auth_type === null, `${label}: failure actor_auth_type should be null`);
  return checks;
}

function backupSessionMaximum() {
  const raw = sql(
    "select row_to_json(t)::text from (select id_, value_ from brainid_setting where name_ = 'security.basic.session_maximum' and coalesce(is_deleted, false) = false limit 1) t",
  );
  if (!raw) return { existed: false, id: null, value: null };
  const line = raw.split('\n').find((entry) => entry.trim().startsWith('{'));
  const row = JSON.parse(line);
  return { existed: true, id: row.id_, value: row.value_ };
}

function setSessionMaximum(maximum) {
  const backup = backupSessionMaximum();
  if (backup.existed) {
    sql(`update brainid_setting set value_ = '${sqlEscape(maximum)}' where id_ = '${sqlEscape(backup.id)}'`);
  } else {
    const id = crypto.randomUUID();
    sql(
      `insert into brainid_setting (id_, name_, value_, desc_, create_by, update_by, is_deleted) values ('${id}', 'security.basic.session_maximum', '${sqlEscape(maximum)}', '', 'SYSTEM', 'SYSTEM', false)`,
    );
    backup.id = id;
  }
  return backup;
}

function restoreSessionMaximum(backup) {
  if (!backup) return;
  try {
    if (backup.existed) {
      sql(`update brainid_setting set value_ = '${sqlEscape(backup.value ?? '')}' where id_ = '${sqlEscape(backup.id)}'`);
    } else if (backup.id) {
      sql(`delete from brainid_setting where id_ = '${sqlEscape(backup.id)}'`);
    }
  } catch (error) {
    console.error(`failed to restore session maximum setting: ${error.message}`);
  }
}

async function runConcurrency(label, baseUrl, username, password, stamp, maximum) {
  const jars = [];
  for (let index = 0; index <= maximum; index += 1) {
    const jar = await loginSuccess(baseUrl, username, password, `${label}-max-${index}-${stamp}`);
    jars.push(jar);
  }
  const expired = await request(baseUrl, jars[0], 'GET', `${API}/session/current_status`, {
    requestId: `${label}-max-expired-${stamp}`,
  });
  assert(
    expired.status === 401 && expired.body?.status === 'EX000203',
    `${label}: oldest session request should be 401 EX000203, got ${expired.status} ${expired.body?.status}`,
  );
  const newest = await request(baseUrl, jars[jars.length - 1], 'GET', `${API}/session/current_status`, {
    requestId: `${label}-max-newest-${stamp}`,
  });
  assert(
    newest.status === 200 && newest.body?.result?.authenticated === true,
    `${label}: newest session should still authenticate (${newest.status})`,
  );
  for (let index = 1; index < jars.length; index += 1) {
    await request(baseUrl, jars[index], 'POST', `${API}/logout`, {
      requestId: `${label}-max-logout-${index}-${stamp}`,
    });
  }
  return {
    expiredStatus: expired.status,
    expiredBodyStatus: expired.body?.status,
    newestAuthenticated: newest.body?.result?.authenticated === true,
  };
}

function createUser(userId, username) {
  sql(
    "insert into brainid_user (id_, username_, password_, data_origin, status_, create_by, update_by, is_deleted, user_type, need_change_password) " +
      "select '" + sqlEscape(userId) + "', '" + sqlEscape(username) + "', password_, data_origin, status_, create_by, update_by, false, 'user', false " +
      "from brainid_user where username_ = '" + sqlEscape(ADMIN_USERNAME) + "' and coalesce(is_deleted, false) = false limit 1",
  );
  const count = sql(`select count(*) from brainid_user where id_ = '${sqlEscape(userId)}'`);
  assert(count === '1', 'failed to create the temporary auth E2E user');
}

async function removeUser(userId, username) {
  try {
    await es('/brainid-audit-*/_delete_by_query?refresh=true', {
      method: 'POST',
      body: { query: { term: { 'actor.id': userId } } },
    });
  } catch (error) {
    console.warn(`auth E2E ES cleanup skipped: ${error.message}`);
  }
  try {
    sql(`delete from brainid_audit where actor_id = '${sqlEscape(userId)}'`);
    sql(`delete from brainid_user where id_ = '${sqlEscape(userId)}'`);
    redisDel(`brainid:auth:login_failure:${userId}`);
    void username;
  } catch (error) {
    console.warn(`auth E2E cleanup failed: ${error.message}`);
  }
}

async function main() {
  const args = process.argv.slice(2);
  if (args.length < 1) {
    console.log(usage());
    process.exit(2);
  }
  const targets = args.length >= 2 ? [['java', args[0]], ['rust', args[1]]] : [['server', args[0]]];
  const stamp = Date.now().toString(36) + crypto.randomBytes(2).toString('hex');
  const username = `gap2auth_${stamp}`;
  const userId = crypto.randomUUID();
  createUser(userId, username);
  let settingBackup = null;
  let failed = false;
  const results = {};
  try {
    for (const [label, baseUrl] of targets) {
      redisDel(`brainid:auth:login_failure:${userId}`);
      results[label] = { audits: await runAuditChecks(label, baseUrl, username, PASSWORD, stamp) };
    }
    if (targets.length >= 2) {
      for (const scenario of ['login', 'logout', 'failure']) {
        const javaShape = results.java.audits[scenario].sql;
        const rustShape = results.rust.audits[scenario].sql;
        results[`${scenario}SqlMatch`] = isDeepStrictEqual(javaShape, rustShape);
        if (!results[`${scenario}SqlMatch`]) {
          console.error('SQL audit mismatch for', scenario, JSON.stringify({ java: javaShape, rust: rustShape }, null, 2));
          failed = true;
        }
      }
    }
    if (SESSION_MAXIMUM !== undefined && SESSION_MAXIMUM !== '') {
      const maximum = Number.parseInt(SESSION_MAXIMUM, 10);
      assert(Number.isInteger(maximum) && maximum > 0, 'BRAINID_E2E_SESSION_MAXIMUM must be a positive integer');
      settingBackup = setSessionMaximum(String(maximum));
      for (const [label, baseUrl] of targets) {
        redisDel(`brainid:auth:login_failure:${userId}`);
        results[label].concurrency = await runConcurrency(label, baseUrl, username, PASSWORD, stamp, maximum);
      }
      if (targets.length >= 2) {
        results.concurrencyMatch = isDeepStrictEqual(
          results.java.concurrency,
          results.rust.concurrency,
        );
        if (!results.concurrencyMatch) {
          console.error('concurrency mismatch', JSON.stringify(results, null, 2));
          failed = true;
        }
      }
    }
    console.log(JSON.stringify({ ok: !failed, username, results }, null, 2));
    if (failed) process.exitCode = 1;
  } finally {
    restoreSessionMaximum(settingBackup);
    await removeUser(userId, username);
  }
}

main().catch((error) => {
  console.error(error.stack || error.message || String(error));
  process.exit(1);
});
