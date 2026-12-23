#!/usr/bin/env node
// End-to-end verification of the auth login HTTP chain against a running server.
//
// Usage:
//   node rust/scripts/e2e-auth-login.mjs <base-url>
//   node rust/scripts/e2e-auth-login.mjs <java-base-url> <rust-base-url>
//
// With one base URL the script runs the scenarios and prints the normalized outcome.
// With two base URLs it runs both and compares the normalized outcomes (the Java original
// against the Rust binary). No cookie values, login secrets or passwords are printed.
//
// Environment:
//   BRAINID_E2E_ADMIN_USERNAME  admin username (default: parsonbyte)
//   BRAINID_E2E_ADMIN_PASSWORD  admin password (default: local stack value Brainid@2026)
//   BRAINID_E2E_REDIS_GUARD=off skip the Redis login-failure / rate-limit counter guard
//   BRAINID_E2E_REDIS_HOST / PORT / DB / PASSWORD  local Redis used by the guard
//                                                  (defaults: localhost / 6379 / 9)

import crypto from 'node:crypto';
import net from 'node:net';

const API = '/apis/brainid.tolim.cn/v1';
const CSRF_COOKIE = '__Host-Csrf-Cookie-9gw1t3s3';
const SESSION_COOKIE = '__Secure-Session-Cookie-44wiygwj';
const REMEMBER_ME_COOKIE = '__Secure-Remember-Me-3y3nu4gd';
const LAST_LOGIN_COOKIE = 'Last-Login-Identity-f2zsb3nr';

const DEFAULT_USERNAME = 'parsonbyte';
const DEFAULT_PASSWORD = 'Brainid@2026';
const GUARD_PATTERNS = ['brainid:auth:login_failure:*', 'brainid:rate_limit:login:*'];

function usage() {
  return [
    'Usage: node rust/scripts/e2e-auth-login.mjs <base-url>',
    '       node rust/scripts/e2e-auth-login.mjs <java-base-url> <rust-base-url>',
  ].join('\n');
}

/** AES-256-GCM wire format of CryptoFacade: base64(iv[12] || ciphertext || tag[16]). */
function encryptPassword(password, secretBase64) {
  const key = Buffer.from(secretBase64, 'base64');
  if (key.length !== 32) {
    throw new Error('login secret is not a 256-bit key');
  }
  const iv = crypto.randomBytes(12);
  const cipher = crypto.createCipheriv('aes-256-gcm', key, iv);
  const ciphertext = Buffer.concat([cipher.update(password, 'utf8'), cipher.final()]);
  const tag = cipher.getAuthTag();
  return Buffer.concat([iv, ciphertext, tag]).toString('base64');
}

class CookieJar {
  constructor() {
    this.cookies = new Map();
  }

  static with(name, value) {
    const jar = new CookieJar();
    jar.cookies.set(name, value);
    return jar;
  }

  /** Applies Set-Cookie like a browser (expired/max-age=0 deletes) and returns normalized effects. */
  store(setCookieHeaders) {
    const changes = [];
    for (const header of setCookieHeaders) {
      const parts = header.split(';');
      const pair = parts[0];
      const equals = pair.indexOf('=');
      if (equals < 0) {
        continue;
      }
      const name = pair.slice(0, equals).trim();
      const value = pair.slice(equals + 1).trim();
      const attributes = parts.slice(1).map((attribute) => attribute.trim());
      const expired =
        value === '' ||
        attributes.some((attribute) => /^max-age\s*=\s*0$/i.test(attribute)) ||
        attributes.some((attribute) => /^expires\s*=.*1970/i.test(attribute));
      if (expired) {
        this.cookies.delete(name);
        changes.push(name + ':cleared');
      } else {
        this.cookies.set(name, value);
        changes.push(name + ':set');
      }
    }
    return [...new Set(changes)].sort();
  }

  header() {
    return [...this.cookies].map(([name, value]) => name + '=' + value).join('; ');
  }

  get(name) {
    return this.cookies.get(name);
  }
}

function normalizeBody(body) {
  if (body === null || body === undefined) {
    return null;
  }
  const value = structuredClone(body);
  if (typeof value === 'object' && value !== null) {
    if (Object.prototype.hasOwnProperty.call(value, 'requestId')) {
      value.requestId = '<requestId>';
    }
    if (
      value.result &&
      typeof value.result === 'object' &&
      Object.prototype.hasOwnProperty.call(value.result, 'secret')
    ) {
      value.result.secret = '<secret>';
    }
    for (const key of Object.keys(value)) {
      if (/^(timestamp|date|time)$/i.test(key)) {
        value[key] = '<timestamp>';
      }
    }
  }
  return value;
}

async function request(baseUrl, jar, method, path, options = {}) {
  const headers = {
    accept: 'application/json, text/plain, */*',
    'x-requested-with': 'XMLHttpRequest',
    ...(options.headers || {}),
  };
  const cookieHeader = jar.header();
  if (cookieHeader) {
    headers.cookie = cookieHeader;
  }
  if (method !== 'GET' && method !== 'HEAD') {
    const csrf = jar.get(CSRF_COOKIE);
    if (csrf) {
      headers['brainid-csrf'] = csrf;
    }
  }
  if (options.body !== undefined && !headers['content-type']) {
    headers['content-type'] = 'application/x-www-form-urlencoded';
  }
  const response = await fetch(new URL(path, baseUrl), {
    method,
    headers,
    body: options.body,
    redirect: 'manual',
  });
  const setCookies =
    typeof response.headers.getSetCookie === 'function' ? response.headers.getSetCookie() : [];
  const cookieChanges = jar.store(setCookies);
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
    textPreview: body === null ? text.slice(0, 160) : undefined,
    cookieChanges,
  };
}

function hasNullResult(body) {
  return (
    body !== null &&
    typeof body === 'object' &&
    Object.prototype.hasOwnProperty.call(body, 'result') &&
    body.result === null
  );
}

async function runFlow(baseUrl, credentials) {
  const steps = {};
  const checks = [];
  const skipped = [];
  const observations = {};
  const check = (name, ok, detail) => {
    checks.push(ok ? { name, ok: true } : { name, ok: false, detail });
  };
  const record = (name, response) => {
    const step = {
      httpStatus: response.httpStatus,
      body: normalizeBody(response.body),
      cookieChanges: response.cookieChanges,
    };
    if (response.textPreview !== undefined && response.textPreview !== '') {
      step.textPreview = response.textPreview;
    }
    steps[name] = step;
    return response;
  };

  // --- (1) successful login -> authenticated session -> logout invalidation ---
  const jar = new CookieJar();
  const publicSecret = record(
    'publicSecret',
    await request(baseUrl, jar, 'GET', `${API}/public_secret?type=login`),
  );
  const secret = publicSecret.body?.result?.secret;
  check(
    'public_secret answers 200 with a 32-byte login secret',
    publicSecret.httpStatus === 200 &&
      typeof secret === 'string' &&
      Buffer.from(secret, 'base64').length === 32,
  );
  if (typeof secret !== 'string') {
    return finish();
  }
  const preLoginSession = jar.get(SESSION_COOKIE);
  check('public_secret sets the session cookie', typeof preLoginSession === 'string');

  const form = new URLSearchParams({
    username: credentials.username,
    password: encryptPassword(credentials.password, secret),
    'remember-me': 'false',
  });
  const login = record(
    'login',
    await request(baseUrl, jar, 'POST', `${API}/login`, {
      headers: { 'content-type': 'application/x-www-form-urlencoded' },
      body: form.toString(),
    }),
  );
  if (login.body?.status === 'require_mfa') {
    observations.loginOutcome = 'require_mfa';
    skipped.push(
      'authenticated session: login returned require_mfa (an active authentication policy requires MFA for this user)',
    );
    check(
      'login reports the require_mfa envelope',
      login.httpStatus === 200 && login.body?.success === false && hasNullResult(login.body),
    );
    return finish();
  }
  check(
    'login answers 200 with status 200 and success true',
    login.httpStatus === 200 && login.body?.status === '200' && login.body?.success === true,
  );
  check('login reply keeps result:null', hasNullResult(login.body));
  if (!(login.httpStatus === 200 && login.body?.success === true)) {
    observations.loginOutcome = 'rejected';
    return finish();
  }
  observations.loginOutcome = 'authenticated';
  check(
    'login rotates the session cookie',
    login.cookieChanges.includes(SESSION_COOKIE + ':set') &&
      typeof jar.get(SESSION_COOKIE) === 'string' &&
      jar.get(SESSION_COOKIE) !== preLoginSession,
  );
  check(
    'login rotates the CSRF token',
    login.cookieChanges.includes(CSRF_COOKIE + ':cleared') &&
      login.cookieChanges.includes(CSRF_COOKIE + ':set'),
  );
  check('login sets Last-Login-Identity', login.cookieChanges.includes(LAST_LOGIN_COOKIE + ':set'));

  const currentStatus = record(
    'currentStatus',
    await request(baseUrl, jar, 'GET', `${API}/session/current_status`),
  );
  check(
    'current_status with the new session reports authenticated:true',
    currentStatus.httpStatus === 200 && currentStatus.body?.result?.authenticated === true,
  );
  if (typeof currentStatus.body?.result?.status === 'string') {
    observations.currentStatus = currentStatus.body.result.status;
  }

  if (typeof preLoginSession === 'string') {
    const oldJar = CookieJar.with(SESSION_COOKIE, preLoginSession);
    const old = await request(baseUrl, oldJar, 'GET', `${API}/session/current_status`);
    record('statusWithPreLoginSession', old);
    check(
      'the pre-login session id no longer authenticates',
      old.httpStatus === 200 && old.body?.result?.authenticated === false,
    );
  }

  const preLogoutSession = jar.get(SESSION_COOKIE);
  const logout = record(
    'logout',
    await request(baseUrl, jar, 'POST', `${API}/logout`),
  );
  check(
    'logout answers 200 with status 200 and success true',
    logout.httpStatus === 200 && logout.body?.status === '200' && logout.body?.success === true,
  );
  check('logout reply keeps result:null', hasNullResult(logout.body));
  check('logout clears the remember-me cookie', logout.cookieChanges.includes(REMEMBER_ME_COOKIE + ':cleared'));
  check('logout clears the CSRF cookie', logout.cookieChanges.includes(CSRF_COOKIE + ':cleared'));
  check(
    'logout rotates to a new anonymous session cookie',
    logout.cookieChanges.includes(SESSION_COOKIE + ':set') &&
      typeof jar.get(SESSION_COOKIE) === 'string' &&
      jar.get(SESSION_COOKIE) !== preLogoutSession,
  );
  const afterLogout = record(
    'currentStatusAfterLogout',
    await request(baseUrl, jar, 'GET', `${API}/session/current_status`),
  );
  check(
    'current_status after logout reports authenticated:false',
    afterLogout.httpStatus === 200 && afterLogout.body?.result?.authenticated === false,
  );
  if (typeof preLogoutSession === 'string') {
    const oldJar = CookieJar.with(SESSION_COOKIE, preLogoutSession);
    const old = await request(baseUrl, oldJar, 'GET', `${API}/session/current_status`);
    record('statusWithPreLogoutSession', old);
    check(
      'the pre-logout session id no longer authenticates',
      old.httpStatus === 200 && old.body?.result?.authenticated === false,
    );
  }

  // --- (2) wrong password -> 400 EX000101, no authentication ---
  const wrongJar = new CookieJar();
  const wrongSecretStep = record(
    'wrongPasswordPublicSecret',
    await request(baseUrl, wrongJar, 'GET', `${API}/public_secret?type=login`),
  );
  const wrongSecret = wrongSecretStep.body?.result?.secret;
  check(
    'public_secret for the wrong-password attempt answers 200 with a secret',
    wrongSecretStep.httpStatus === 200 && typeof wrongSecret === 'string',
  );
  if (typeof wrongSecret === 'string') {
    const wrongForm = new URLSearchParams({
      username: credentials.username,
      password: encryptPassword('brainid-e2e-wrong-password', wrongSecret),
      'remember-me': 'false',
    });
    const wrong = record(
      'wrongPasswordLogin',
      await request(baseUrl, wrongJar, 'POST', `${API}/login`, {
        headers: { 'content-type': 'application/x-www-form-urlencoded' },
        body: wrongForm.toString(),
      }),
    );
    check(
      'wrong password answers 400 with EX000101 and success false',
      wrong.httpStatus === 400 &&
        wrong.body?.status === 'EX000101' &&
        wrong.body?.success === false &&
        typeof wrong.body?.message === 'string' &&
        wrong.body.message.length > 0,
    );
    check('wrong password reply keeps result:null', hasNullResult(wrong.body));
    const afterWrong = record(
      'currentStatusAfterWrongPassword',
      await request(baseUrl, wrongJar, 'GET', `${API}/session/current_status`),
    );
    check(
      'wrong password does not authenticate the session',
      afterWrong.httpStatus === 200 && afterWrong.body?.result?.authenticated === false,
    );
  }

  return finish();

  function finish() {
    const failures = checks.filter((entry) => !entry.ok);
    return {
      baseUrl,
      passed: failures.length === 0,
      observations,
      skipped,
      steps,
      checks: { total: checks.length, passed: checks.length - failures.length, failures },
    };
  }
}

// --- minimal Redis RESP client used only to snapshot/restore login-failure / rate-limit counters ---
function parseResp(buffer, offset) {
  if (offset >= buffer.length) {
    return null;
  }
  const type = buffer[offset];
  if (type === 43 || type === 45 || type === 58) {
    const end = buffer.indexOf('\r\n', offset + 1);
    if (end < 0) {
      return null;
    }
    const payload = buffer.toString('utf8', offset + 1, end);
    if (type === 58) {
      return { value: Number(payload), next: end + 2 };
    }
    if (type === 45) {
      return { error: new Error(payload), next: end + 2 };
    }
    return { value: payload, next: end + 2 };
  }
  if (type === 36) {
    const end = buffer.indexOf('\r\n', offset + 1);
    if (end < 0) {
      return null;
    }
    const length = Number(buffer.toString('utf8', offset + 1, end));
    if (length === -1) {
      return { value: null, next: end + 2 };
    }
    const start = end + 2;
    const stop = start + length;
    if (buffer.length < stop + 2) {
      return null;
    }
    return { value: buffer.toString('utf8', start, stop), next: stop + 2 };
  }
  if (type === 42) {
    const end = buffer.indexOf('\r\n', offset + 1);
    if (end < 0) {
      return null;
    }
    const count = Number(buffer.toString('utf8', offset + 1, end));
    if (count === -1) {
      return { value: null, next: end + 2 };
    }
    let cursor = end + 2;
    const items = [];
    for (let index = 0; index < count; index += 1) {
      const item = parseResp(buffer, cursor);
      if (item === null) {
        return null;
      }
      if (item.error) {
        return item;
      }
      items.push(item.value);
      cursor = item.next;
    }
    return { value: items, next: cursor };
  }
  throw new Error('unexpected RESP reply prefix');
}

class RespConnection {
  constructor(socket) {
    this.socket = socket;
    this.buffer = Buffer.alloc(0);
    this.pending = [];
    socket.on('data', (chunk) => this.onData(chunk));
    socket.on('error', (error) => this.fail(error));
    socket.on('close', () => this.fail(new Error('redis connection closed')));
  }

  static open({ host, port, db, password, timeoutMs = 1500 }) {
    return new Promise((resolve, reject) => {
      const socket = net.createConnection({ host, port: Number(port) });
      const timer = setTimeout(() => {
        socket.destroy();
        reject(new Error('redis connection timed out'));
      }, timeoutMs);
      socket.once('connect', async () => {
        clearTimeout(timer);
        const connection = new RespConnection(socket);
        try {
          if (password) {
            await connection.command('AUTH', password);
          }
          await connection.command('SELECT', String(db));
          resolve(connection);
        } catch (error) {
          connection.close();
          reject(error);
        }
      });
      socket.once('error', (error) => {
        clearTimeout(timer);
        reject(error);
      });
    });
  }

  command(...args) {
    const payload =
      '*' +
      args.length +
      '\r\n' +
      args
        .map((argument) => {
          const text = String(argument);
          return '$' + Buffer.byteLength(text) + '\r\n' + text + '\r\n';
        })
        .join('');
    return new Promise((resolve, reject) => {
      this.pending.push({ resolve, reject });
      this.socket.write(payload);
    });
  }

  onData(chunk) {
    this.buffer = Buffer.concat([this.buffer, chunk]);
    for (;;) {
      let parsed;
      try {
        parsed = parseResp(this.buffer, 0);
      } catch (error) {
        this.fail(error);
        return;
      }
      if (parsed === null) {
        break;
      }
      this.buffer = this.buffer.subarray(parsed.next);
      const pending = this.pending.shift();
      if (!pending) {
        continue;
      }
      if (parsed.error) {
        pending.reject(parsed.error);
      } else {
        pending.resolve(parsed.value);
      }
    }
  }

  fail(error) {
    for (const pending of this.pending.splice(0)) {
      pending.reject(error);
    }
  }

  close() {
    this.socket.destroy();
  }
}

async function scanKeys(client, pattern) {
  const keys = [];
  let cursor = '0';
  do {
    const reply = await client.command('SCAN', cursor, 'MATCH', pattern, 'COUNT', '1000');
    cursor = String(reply[0]);
    keys.push(...reply[1]);
  } while (cursor !== '0');
  return keys;
}

async function snapshotCounters(client) {
  const snapshot = new Map();
  for (const pattern of GUARD_PATTERNS) {
    for (const key of await scanKeys(client, pattern)) {
      if (snapshot.has(key)) {
        continue;
      }
      if ((await client.command('TYPE', key)) !== 'string') {
        continue;
      }
      const value = await client.command('GET', key);
      const pttl = await client.command('PTTL', key);
      snapshot.set(key, { value, pttl });
    }
  }
  return snapshot;
}

async function restoreCounters(client, snapshot) {
  const current = new Set();
  for (const pattern of GUARD_PATTERNS) {
    for (const key of await scanKeys(client, pattern)) {
      current.add(key);
    }
  }
  for (const key of current) {
    if (!snapshot.has(key)) {
      await client.command('DEL', key);
    }
  }
  for (const [key, entry] of snapshot) {
    if (entry.pttl > 0) {
      await client.command('SET', key, entry.value, 'PX', String(entry.pttl));
    } else {
      await client.command('SET', key, entry.value);
    }
  }
}

let redisGuardUnavailable = false;

/**
 * Repeated runs would increment the admin login-failure counter (default lock after 3 failures)
 * and the login rate limit. Snapshot those local Redis counters, zero them for the run, then
 * restore them exactly, so the verification is repeatable without locking the admin account.
 */
async function withRedisGuard(run) {
  const disabled =
    process.argv.includes('--no-redis-guard') ||
    ['off', 'false', '0'].includes(String(process.env.BRAINID_E2E_REDIS_GUARD || '').toLowerCase());
  if (disabled || redisGuardUnavailable) {
    return run();
  }
  const host = process.env.BRAINID_E2E_REDIS_HOST || process.env.SPRING_DATA_REDIS_HOST || 'localhost';
  const port = process.env.BRAINID_E2E_REDIS_PORT || process.env.SPRING_DATA_REDIS_PORT || '6379';
  const db = process.env.BRAINID_E2E_REDIS_DB || process.env.SPRING_DATA_REDIS_DATABASE || '9';
  const password = process.env.BRAINID_E2E_REDIS_PASSWORD || '';
  let client;
  try {
    client = await RespConnection.open({ host, port, db, password });
  } catch (error) {
    redisGuardUnavailable = true;
    console.error(
      'e2e-auth-login: Redis guard unavailable (' +
        error.message +
        '); login failure/rate-limit counters are not restored. Repeated runs may lock the admin account.',
    );
    return run();
  }
  let snapshot;
  try {
    snapshot = await snapshotCounters(client);
    if (snapshot.size > 0) {
      await client.command('DEL', ...snapshot.keys());
    }
  } catch (error) {
    client.close();
    redisGuardUnavailable = true;
    console.error('e2e-auth-login: Redis guard failed (' + error.message + '); continuing without it');
    return run();
  }
  try {
    return await run();
  } finally {
    try {
      await restoreCounters(client, snapshot);
    } catch (error) {
      console.error('e2e-auth-login: restoring Redis counters failed: ' + error.message);
    }
    client.close();
  }
}

function canonical(value) {
  if (Array.isArray(value)) {
    return value.map(canonical);
  }
  if (value && typeof value === 'object') {
    const result = {};
    for (const key of Object.keys(value).sort()) {
      result[key] = canonical(value[key]);
    }
    return result;
  }
  return value;
}

function sameJson(left, right) {
  return JSON.stringify(canonical(left)) === JSON.stringify(canonical(right));
}

async function main() {
  const args = process.argv.slice(2).filter((argument) => argument !== '--no-redis-guard');
  if (args.length === 0 || args.includes('--help') || args.includes('-h')) {
    console.log(usage());
    process.exit(args.length === 0 ? 2 : 0);
  }
  if (args.length > 2) {
    console.error(usage());
    process.exit(2);
  }
  const credentials = {
    username: process.env.BRAINID_E2E_ADMIN_USERNAME || DEFAULT_USERNAME,
    password: process.env.BRAINID_E2E_ADMIN_PASSWORD || DEFAULT_PASSWORD,
  };
  const bases = args.map((argument) => argument.replace(/\/+$/, ''));
  for (const base of bases) {
    const parsed = new URL(base);
    if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
      throw new Error('base URL must be http(s): ' + base);
    }
  }

  const outcomes = await withRedisGuard(async () => {
    const results = [];
    for (const base of bases) {
      results.push(await runFlow(base, credentials));
    }
    return results;
  });

  if (outcomes.length === 1) {
    const outcome = outcomes[0];
    console.log(JSON.stringify(outcome, null, 2));
    process.exitCode = outcome.passed ? 0 : 1;
    return;
  }

  const [java, rust] = outcomes;
  const diffs = [];
  const javaSteps = Object.keys(java.steps);
  const rustSteps = Object.keys(rust.steps);
  for (const step of new Set([...javaSteps, ...rustSteps])) {
    if (!sameJson(java.steps[step], rust.steps[step])) {
      diffs.push({ step, java: java.steps[step] ?? null, rust: rust.steps[step] ?? null });
    }
  }
  const match = diffs.length === 0 && java.passed && rust.passed;
  const summary = {
    match,
    javaBaseUrl: java.baseUrl,
    rustBaseUrl: rust.baseUrl,
    comparedSteps: Object.keys(java.steps).filter((step) => step in rust.steps),
    observations: { java: java.observations, rust: rust.observations },
    skipped: { java: java.skipped, rust: rust.skipped },
    checks: {
      java: { total: java.checks.total, passed: java.checks.passed, failures: java.checks.failures },
      rust: { total: rust.checks.total, passed: rust.checks.passed, failures: rust.checks.failures },
    },
    diffs,
  };
  console.log(JSON.stringify(summary, null, 2));
  process.exitCode = match ? 0 : 1;
}

main().catch((error) => {
  console.error('e2e-auth-login: ' + (error && error.stack ? error.stack : error));
  process.exit(1);
});
