import crypto from 'node:crypto';
import net from 'node:net';

const API = '/apis/brainid.tolim.cn/v1';
const CSRF_COOKIE = '__Host-Csrf-Cookie-9gw1t3s3';
const SESSION_COOKIE = '__Secure-Session-Cookie-44wiygwj';
const UC_CALLBACK_PATH = '/login/oauth2/code/uc';
const DEFAULT_USERNAME = 'parsonbyte';
const DEFAULT_PASSWORD = 'Brainid@2026';
const GUARD_PATTERNS = ['brainid:auth:login_failure:*', 'brainid:rate_limit:login:*'];
const ACCEPT_HTML = 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8';

function usage() {
  return [
    'Usage: node rust/scripts/e2e-saved-redirect.mjs <auth-url> <uc-url>',
    '       node rust/scripts/e2e-saved-redirect.mjs <java-auth-url> <java-uc-url> <rust-auth-url> <rust-uc-url>',
    '',
    'Seed the JWT fixture first with node rust/scripts/e2e-jwt-seed.mjs.',
  ].join('\n');
}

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

  set(name, value) {
    this.cookies.set(name, value);
  }
}

function sessionCookieSlots(value) {
  if (!value) {
    return null;
  }
  if (!value.startsWith('v1.')) {
    return ['<raw>'];
  }
  let raw;
  try {
    raw = Buffer.from(value.slice(3), 'base64url').toString('utf8');
  } catch {
    return ['<invalid>'];
  }
  const slots = [];
  for (const entry of raw.split('&')) {
    const equals = entry.indexOf('=');
    if (equals > 0) {
      slots.push(entry.slice(0, equals));
    }
  }
  return [...new Set(slots)].sort();
}

async function request(baseUrl, jar, method, path, options = {}) {
  const headers = {
    accept: 'application/json, text/plain, */*',
    ...(options.headers || {}),
  };
  const cookieHeader = options.jar ? options.jar.header() : jar.header();
  if (cookieHeader) {
    headers.cookie = cookieHeader;
  }
  if (method !== 'GET' && method !== 'HEAD' && path.startsWith(API)) {
    const csrf = jar.get(CSRF_COOKIE);
    if (csrf) {
      headers['brainid-csrf'] = csrf;
    }
  }
  if (options.body !== undefined && !headers['content-type']) {
    headers['content-type'] = 'application/x-www-form-urlencoded';
  }
  let response;
  try {
    response = await fetch(new URL(path, baseUrl), {
      method,
      headers,
      body: options.body,
      redirect: 'manual',
    });
  } catch (error) {
    const cause = error && error.cause && error.cause.message ? ' (' + error.cause.message + ')' : '';
    throw new Error('request failed: ' + method + ' ' + path.split('?')[0] + ': ' + (error.message || error) + cause);
  }
  const setCookies =
    typeof response.headers.getSetCookie === 'function' ? response.headers.getSetCookie() : [];
  const previousSessionCookie = jar.get(SESSION_COOKIE);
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
    location: response.headers.get('location'),
    contentType: response.headers.get('content-type'),
    text,
    body,
    cookieChanges,
    sessionCookieChanged: jar.get(SESSION_COOKIE) !== previousSessionCookie,
  };
}

function normalizeBody(value) {
  if (value === null || value === undefined) {
    return null;
  }
  const result = structuredClone(value);
  if (result && typeof result === 'object') {
    if (Object.prototype.hasOwnProperty.call(result, 'requestId')) {
      result.requestId = '<requestId>';
    }
    if (
      result.result &&
      typeof result.result === 'object' &&
      Object.prototype.hasOwnProperty.call(result.result, 'secret')
    ) {
      result.result.secret = '<secret>';
    }
  }
  return result;
}

function replaceBases(value, bases) {
  let result = String(value);
  for (const [label, base] of Object.entries(bases)) {
    result = result.split(base).join('<' + label + '>');
  }
  return result;
}

function originLabel(origin, bases) {
  for (const [label, base] of Object.entries(bases)) {
    try {
      if (new URL(base).origin === origin) {
        return '<' + label + '>';
      }
    } catch {
      return '<invalid>';
    }
  }
  return '<other>';
}

function normalizeQueryValue(key, value, bases) {
  if (key === 'state') {
    return '<state>';
  }
  if (key === 'nonce') {
    return '<nonce>';
  }
  if (key === 'code_challenge') {
    return '<code_challenge>';
  }
  if (key === 'code') {
    return '<authorization_code>';
  }
  if (key === 'id_token_hint') {
    return '<id_token_hint>';
  }
  if (key === 'redirect_uri' || key === 'post_logout_redirect_uri') {
    return replaceBases(value, bases);
  }
  if (key === 'iss') {
    return value === bases.auth ? '<auth>' : replaceBases(value, bases);
  }
  if (key === 'scope') {
    return value.split(/\s+/).filter(Boolean).sort().join(' ');
  }
  return value;
}

function normalizeLocation(location, baseUrl, bases) {
  if (!location) {
    return null;
  }
  let url;
  try {
    url = new URL(location, baseUrl);
  } catch {
    return { unparsed: '<unparseable>' };
  }
  const params = [...url.searchParams.entries()]
    .map(([key, value]) => [key, normalizeQueryValue(key, value, bases)])
    .sort(([left], [right]) => left.localeCompare(right));
  return {
    origin: originLabel(url.origin, bases),
    pathname: url.pathname,
    params,
  };
}

function paramsMap(location) {
  const map = new Map();
  for (const [key, value] of location?.params || []) {
    if (!map.has(key)) {
      map.set(key, []);
    }
    map.get(key).push(value);
  }
  return map;
}

function isJwt(value) {
  return typeof value === 'string' && value.split('.').length === 3 && value.split('.').every((part) => part.length > 0);
}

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
      'e2e-saved-redirect: Redis guard unavailable (' +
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
    console.error('e2e-saved-redirect: Redis guard failed (' + error.message + '); continuing without it');
    return run();
  }
  try {
    return await run();
  } finally {
    try {
      await restoreCounters(client, snapshot);
    } catch (error) {
      console.error('e2e-saved-redirect: restoring Redis counters failed: ' + error.message);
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


const JWT_SSO_PATH = API + '/authorize/jwt/rt_jwt_e2e_app/sso';
const SAVED_REDIRECT_ATTRIBUTE = 'sessionAttr:BRAINID_SECURITY_SAVED_REDIRECT';
const SAVED_REDIRECT_CLASS = 'cn.tolim.brainid.support.security.savedredirect.SavedRedirect';
const SAVED_PARAMETER_CLASS = 'cn.tolim.brainid.support.security.savedredirect.SavedRedirect$Parameter';

function sessionIdFromCookie(value) {
  if (!value || !value.startsWith('v1.')) {
    return null;
  }
  let raw;
  try {
    raw = Buffer.from(value.slice(3), 'base64url').toString('utf8');
  } catch {
    return null;
  }
  for (const entry of raw.split('&')) {
    const equals = entry.indexOf('=');
    if (equals > 0 && entry.slice(0, equals) === 'uc') {
      return decodeURIComponent(entry.slice(equals + 1));
    }
  }
  return null;
}

async function withRedisClient(run) {
  const host = process.env.BRAINID_E2E_REDIS_HOST || process.env.SPRING_DATA_REDIS_HOST || 'localhost';
  const port = process.env.BRAINID_E2E_REDIS_PORT || process.env.SPRING_DATA_REDIS_PORT || '6379';
  const db = process.env.BRAINID_E2E_REDIS_DB || process.env.SPRING_DATA_REDIS_DATABASE || '9';
  const password = process.env.BRAINID_E2E_REDIS_PASSWORD || '';
  const client = await RespConnection.open({ host, port, db, password });
  try {
    return await run(client);
  } finally {
    client.close();
  }
}

async function readSavedRedirect(sessionId) {
  if (!sessionId) {
    return null;
  }
  return withRedisClient(async (client) => {
    const raw = await client.command('HGET', 'brainid:session:sessions:' + sessionId, SAVED_REDIRECT_ATTRIBUTE);
    if (typeof raw !== 'string' || raw.trim() === '') {
      return null;
    }
    try {
      return JSON.parse(raw);
    } catch {
      return { unparsable: true };
    }
  });
}

function normalizeSavedRedirect(value) {
  if (!value || typeof value !== 'object') {
    return null;
  }
  const parameters = Array.isArray(value.parameters) && Array.isArray(value.parameters[1]) ? value.parameters[1] : [];
  return {
    class: value['@class'] ?? null,
    action: value.action ?? null,
    method: value.method ?? null,
    rawQuery: value.rawQuery ?? null,
    listClass: Array.isArray(value.parameters) ? value.parameters[0] : null,
    parameters: parameters
      .map((parameter) => ({
        class: parameter['@class'] ?? null,
        key: parameter.key ?? null,
        value: parameter.value ?? null,
      }))
      .sort((left, right) => String(left.key).localeCompare(String(right.key))),
  };
}

function decodeHtml(value) {
  return String(value)
    .replaceAll('&amp;', '&')
    .replaceAll('&lt;', '<')
    .replaceAll('&gt;', '>')
    .replaceAll('&quot;', '"')
    .replaceAll('&#39;', "'");
}

function parseResumeForm(body) {
  const action = /<form id="resumeForm" method="post" action="([^"]*)"/.exec(body);
  const inputs = [];
  for (const match of body.matchAll(/<input type="hidden" name="([^"]*)" value="([^"]*)"\/>/g)) {
    inputs.push([decodeHtml(match[1]), decodeHtml(match[2])]);
  }
  inputs.sort((left, right) => left[0].localeCompare(right[0]) || left[1].localeCompare(right[1]));
  return {
    action: action ? decodeHtml(action[1]) : null,
    inputs,
    autoSubmit: body.includes("document.getElementById('resumeForm').submit()"),
    title: body.includes('<title>Continue</title>'),
  };
}

async function runFlow(pair, credentials) {
  const { role, authBase, ucBase } = pair;
  const bases = { auth: authBase, uc: ucBase };
  const steps = {};
  const checks = [];
  const observations = {};
  const check = (name, ok, detail) => {
    checks.push(ok ? { name, ok: true } : { name, ok: false, detail });
  };
  const record = (name, step) => {
    steps[name] = step;
    if (process.env.BRAINID_E2E_SAVED_REDIRECT_DEBUG) {
      console.error('e2e-saved-redirect:', role || 'server', name, JSON.stringify(step).slice(0, 500));
    }
  };
  const finish = () => ({
    role,
    baseUrls: bases,
    passed: checks.every((entry) => entry.ok),
    checks: {
      total: checks.length,
      passed: checks.filter((entry) => entry.ok).length,
      failures: checks.filter((entry) => !entry.ok),
    },
    observations,
    steps,
  });
  const baseStep = (response, jar) => ({
    httpStatus: response.httpStatus,
    cookieChanges: response.cookieChanges,
    sessionSlots: sessionCookieSlots(jar.get(SESSION_COOKIE)),
    sessionCookieChanged: response.sessionCookieChanged,
  });
  const html = { headers: { accept: ACCEPT_HTML } };

  async function oidcLogin(jar) {
    const start = await request(ucBase, jar, 'GET', '/oauth2/authorization/uc', html);
    if (start.httpStatus !== 302 || !start.location) {
      return { ok: false, stage: 'start', response: start };
    }
    const authorize = await request(authBase, jar, 'GET', start.location, html);
    if (authorize.httpStatus !== 302 || !authorize.location) {
      return { ok: false, stage: 'authorize', response: authorize };
    }
    const publicSecret = await request(authBase, jar, 'GET', API + '/public_secret?type=login');
    const loginSecret = publicSecret.body?.result?.secret;
    if (typeof loginSecret !== 'string') {
      return { ok: false, stage: 'publicSecret', response: publicSecret };
    }
    const form = new URLSearchParams({
      username: credentials.username,
      password: encryptPassword(credentials.password, loginSecret),
      'remember-me': 'false',
    });
    const login = await request(authBase, jar, 'POST', API + '/login', {
      headers: { 'content-type': 'application/x-www-form-urlencoded' },
      body: form.toString(),
    });
    if (login.httpStatus !== 200 || login.body?.success !== true) {
      return { ok: false, stage: 'login', response: login };
    }
    const loginContinue = await request(authBase, jar, 'GET', API + '/login/continue');
    if (loginContinue.httpStatus !== 302 || !loginContinue.location) {
      return { ok: false, stage: 'loginContinue', response: loginContinue };
    }
    const grant = await request(authBase, jar, 'GET', loginContinue.location, html);
    if (grant.httpStatus !== 302 || !grant.location) {
      return { ok: false, stage: 'grant', response: grant };
    }
    const callback = await request(ucBase, jar, 'GET', grant.location, html);
    return { ok: true, start, authorize, publicSecret, login, loginContinue, grant, callback };
  }

  // Scenario 1: anonymous GET protocol request -> saved redirect -> OIDC login -> GET resume.
  const getJar = new CookieJar();
  const targetGet = 'https://app.example.test/jwt/sso?from=saved';
  const getQuery = 'target_url=' + encodeURIComponent(targetGet) + '&extra=one';
  const anonGet = await request(ucBase, getJar, 'GET', JWT_SSO_PATH + '?' + getQuery, html);
  record('anonymousProtocolGet', { ...baseStep(anonGet, getJar), location: normalizeLocation(anonGet.location, ucBase, bases) });
  check(
    'anonymous GET protocol request redirects to the UC login entry and creates an anonymous UC session',
    anonGet.httpStatus === 302 &&
      normalizeLocation(anonGet.location, ucBase, bases)?.origin === '<uc>' &&
      normalizeLocation(anonGet.location, ucBase, bases)?.pathname === '/login' &&
      anonGet.sessionCookieChanged === true &&
      JSON.stringify(sessionCookieSlots(getJar.get(SESSION_COOKIE))) === JSON.stringify(['uc']),
    'status=' + anonGet.httpStatus + ' location=' + anonGet.location + ' slots=' + JSON.stringify(sessionCookieSlots(getJar.get(SESSION_COOKIE))),
  );
  const getSessionId = sessionIdFromCookie(getJar.get(SESSION_COOKIE));
  const savedGet = normalizeSavedRedirect(await readSavedRedirect(getSessionId));
  record('savedRedirectAfterGet', savedGet);
  check(
    'anonymous GET stores the Java SavedRedirect JSON attribute in the UC session',
    savedGet !== null &&
      savedGet.class === SAVED_REDIRECT_CLASS &&
      savedGet.action === JWT_SSO_PATH &&
      savedGet.method === 'GET' &&
      savedGet.rawQuery === getQuery &&
      savedGet.listClass === 'java.util.ArrayList' &&
      JSON.stringify(savedGet.parameters) === JSON.stringify([
        { class: SAVED_PARAMETER_CLASS, key: 'extra', value: 'one' },
        { class: SAVED_PARAMETER_CLASS, key: 'target_url', value: targetGet },
      ]),
    JSON.stringify(savedGet),
  );

  const getLogin = await oidcLogin(getJar);
  if (!getLogin.ok) {
    record('loginFailureForGet', { stage: getLogin.stage, httpStatus: getLogin.response.httpStatus, body: normalizeBody(getLogin.response.body) });
    return finish();
  }
  record('ucAuthorizeForGet', {
    ...baseStep(getLogin.start, getJar),
    location: normalizeLocation(getLogin.start.location, ucBase, bases),
  });
  record('authLoginForGet', {
    authorizeStatus: getLogin.authorize.httpStatus,
    loginStatus: getLogin.login.httpStatus,
    loginSuccess: getLogin.login.body?.success === true,
    grantStatus: getLogin.grant.httpStatus,
  });
  const getCallback = getLogin.callback;
  record('ucCallbackSavedGet', {
    ...baseStep(getCallback, getJar),
    location: normalizeLocation(getCallback.location, ucBase, bases),
  });
  const getResumed = normalizeLocation(getCallback.location, ucBase, bases);
  check(
    'OIDC callback resumes the saved GET redirect with the original raw query',
    getCallback.httpStatus === 302 &&
      getResumed?.origin === '<uc>' &&
      getResumed?.pathname === JWT_SSO_PATH &&
      JSON.stringify(getResumed?.params) === JSON.stringify(
        normalizeLocation(JWT_SSO_PATH + '?' + getQuery, ucBase, bases).params
      ),
    'status=' + getCallback.httpStatus + ' location=' + getCallback.location,
  );
  check(
    'OIDC callback rotates the session, keeps the auth slot and adds the UC slot',
    getCallback.sessionCookieChanged === true &&
      JSON.stringify(sessionCookieSlots(getJar.get(SESSION_COOKIE))) === JSON.stringify(['auth', 'uc']),
    'slots=' + JSON.stringify(sessionCookieSlots(getJar.get(SESSION_COOKIE))) + ' changed=' + getCallback.sessionCookieChanged,
  );
  const getNewSessionId = sessionIdFromCookie(getJar.get(SESSION_COOKIE));
  const getSavedCleared = (await readSavedRedirect(getNewSessionId)) === null;
  record('savedRedirectStateAfterGetCallback', { newSession: Boolean(getNewSessionId), savedRedirectCleared: getSavedCleared });
  check('the saved redirect attribute is removed from the new UC session after GET resume', getSavedCleared === true, 'savedRedirectCleared=' + getSavedCleared);
  if (getCallback.httpStatus === 302 && getCallback.location) {
    const resumedGet = await request(ucBase, getJar, 'GET', getCallback.location, html);
    const resumedGetText = resumedGet.text || '';
    record('resumedJwtSsoGet', {
      httpStatus: resumedGet.httpStatus,
      contentType: resumedGet.contentType,
      hasIdTokenInput: resumedGetText.includes('name="id_token"'),
      echoesSavedTargetUrl: resumedGetText.includes(targetGet),
      hasRedirectTitle: resumedGetText.includes('<title>Redirect - BrainID</title>'),
    });
    check(
      'following the resumed GET URL issues a JWT SSO response for the now authenticated session',
      resumedGet.httpStatus === 200 &&
        resumedGetText.includes('name="id_token"') &&
        resumedGetText.includes(targetGet),
      'status=' + resumedGet.httpStatus + ' hasIdToken=' + resumedGetText.includes('name="id_token"'),
    );
  }
  const getStatus = await request(ucBase, getJar, 'GET', API + '/session/current_status');
  record('ucCurrentStatusAfterGetResume', { httpStatus: getStatus.httpStatus, authenticated: getStatus.body?.result?.authenticated === true });
  check('the UC session created by the GET resume is authenticated', getStatus.httpStatus === 200 && getStatus.body?.result?.authenticated === true, 'status=' + getStatus.httpStatus);

  // Scenario 2: anonymous POST protocol request (query + form parameters) -> HTML auto-submit resume.
  const postJar = new CookieJar();
  const targetPost = 'https://app.example.test/jwt/sso?from=post';
  const postQuery = 'via=query&extra=first';
  const postBody = new URLSearchParams({
    target_url: targetPost,
    posted: 'yes',
    extra: 'second',
  }).toString();
  const anonPost = await request(ucBase, postJar, 'POST', JWT_SSO_PATH + '?' + postQuery, {
    headers: { accept: ACCEPT_HTML, 'content-type': 'application/x-www-form-urlencoded' },
    body: postBody,
  });
  record('anonymousProtocolPost', { ...baseStep(anonPost, postJar), location: normalizeLocation(anonPost.location, ucBase, bases) });
  check(
    'anonymous POST protocol request redirects to the UC login entry and creates an anonymous UC session',
    anonPost.httpStatus === 302 &&
      normalizeLocation(anonPost.location, ucBase, bases)?.pathname === '/login' &&
      anonPost.sessionCookieChanged === true &&
      JSON.stringify(sessionCookieSlots(postJar.get(SESSION_COOKIE))) === JSON.stringify(['uc']),
    'status=' + anonPost.httpStatus + ' location=' + anonPost.location,
  );
  const postSessionId = sessionIdFromCookie(postJar.get(SESSION_COOKIE));
  const savedPost = normalizeSavedRedirect(await readSavedRedirect(postSessionId));
  record('savedRedirectAfterPost', savedPost);
  check(
    'anonymous POST stores a Java SavedRedirect JSON with method POST, first values and the raw query',
    savedPost !== null &&
      savedPost.class === SAVED_REDIRECT_CLASS &&
      savedPost.action === JWT_SSO_PATH &&
      savedPost.method === 'POST' &&
      savedPost.rawQuery === postQuery &&
      savedPost.listClass === 'java.util.ArrayList' &&
      JSON.stringify(savedPost.parameters) === JSON.stringify([
        { class: SAVED_PARAMETER_CLASS, key: 'extra', value: 'first' },
        { class: SAVED_PARAMETER_CLASS, key: 'posted', value: 'yes' },
        { class: SAVED_PARAMETER_CLASS, key: 'target_url', value: targetPost },
        { class: SAVED_PARAMETER_CLASS, key: 'via', value: 'query' },
      ]),
    JSON.stringify(savedPost),
  );

  const postLogin = await oidcLogin(postJar);
  if (!postLogin.ok) {
    record('loginFailureForPost', { stage: postLogin.stage, httpStatus: postLogin.response.httpStatus, body: normalizeBody(postLogin.response.body) });
    return finish();
  }
  const postCallback = postLogin.callback;
  const resumeForm = parseResumeForm(postCallback.text || '');
  record('ucCallbackSavedPost', {
    ...baseStep(postCallback, postJar),
    contentType: postCallback.contentType,
    location: postCallback.location,
    resumeForm,
  });
  check(
    'OIDC callback renders the Java POST auto-submit form for the saved request',
    postCallback.httpStatus === 200 &&
      postCallback.location === null &&
      (postCallback.contentType || '').startsWith('text/html') &&
      resumeForm.title === true &&
      resumeForm.autoSubmit === true &&
      resumeForm.action === JWT_SSO_PATH &&
      JSON.stringify(resumeForm.inputs) === JSON.stringify([
        ['extra', 'first'],
        ['posted', 'yes'],
        ['target_url', targetPost],
        ['via', 'query'],
      ]),
    'status=' + postCallback.httpStatus + ' form=' + JSON.stringify(resumeForm),
  );
  check(
    'the POST resume callback rotates the session and keeps both cookie slots',
    postCallback.sessionCookieChanged === true &&
      JSON.stringify(sessionCookieSlots(postJar.get(SESSION_COOKIE))) === JSON.stringify(['auth', 'uc']),
    'slots=' + JSON.stringify(sessionCookieSlots(postJar.get(SESSION_COOKIE))),
  );
  const postNewSessionId = sessionIdFromCookie(postJar.get(SESSION_COOKIE));
  const postSavedCleared = (await readSavedRedirect(postNewSessionId)) === null;
  record('savedRedirectStateAfterPostCallback', { newSession: Boolean(postNewSessionId), savedRedirectCleared: postSavedCleared });
  check('the saved redirect attribute is removed from the new UC session after POST resume', postSavedCleared === true, 'savedRedirectCleared=' + postSavedCleared);
  if (resumeForm.action) {
    const submitBody = new URLSearchParams(resumeForm.inputs).toString();
    const submitted = await request(ucBase, postJar, 'POST', resumeForm.action, {
      headers: { accept: ACCEPT_HTML, 'content-type': 'application/x-www-form-urlencoded' },
      body: submitBody,
    });
    const submittedText = submitted.text || '';
    record('resumedJwtSsoPost', {
      httpStatus: submitted.httpStatus,
      contentType: submitted.contentType,
      hasIdTokenInput: submittedText.includes('name="id_token"'),
      echoesSavedTargetUrl: submittedText.includes(targetPost),
      hasRedirectTitle: submittedText.includes('<title>Redirect - BrainID</title>'),
    });
    check(
      'submitting the resume form issues a JWT SSO response for the now authenticated session',
      submitted.httpStatus === 200 &&
        submittedText.includes('name="id_token"') &&
        submittedText.includes(targetPost),
      'status=' + submitted.httpStatus,
    );
  }
  observations.savedRedirectRoundTrip = 'GET redirect + POST auto-submit form';
  return finish();
}

async function main() {
  const args = process.argv.slice(2).filter((argument) => argument !== '--no-redis-guard');
  if (args.length === 0 || args.includes('--help') || args.includes('-h')) {
    console.log(usage());
    process.exit(args.length === 0 ? 2 : 0);
  }
  if (args.length !== 2 && args.length !== 4) {
    console.error(usage());
    process.exit(2);
  }
  const pairs = [];
  if (args.length === 2) {
    pairs.push({ role: null, authBase: args[0], ucBase: args[1] });
  } else {
    pairs.push({ role: 'java', authBase: args[0], ucBase: args[1] });
    pairs.push({ role: 'rust', authBase: args[2], ucBase: args[3] });
  }
  for (const pair of pairs) {
    for (const value of [pair.authBase, pair.ucBase]) {
      const parsed = new URL(value);
      if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
        throw new Error('base URL must be http(s): ' + value);
      }
    }
    pair.authBase = pair.authBase.replace(/\/+$/, '');
    pair.ucBase = pair.ucBase.replace(/\/+$/, '');
    if (new URL(pair.authBase).hostname !== new URL(pair.ucBase).hostname) {
      throw new Error('auth and uc URLs must share a hostname for the shared browser cookie jar');
    }
  }
  const credentials = {
    username: process.env.BRAINID_E2E_ADMIN_USERNAME || DEFAULT_USERNAME,
    password: process.env.BRAINID_E2E_ADMIN_PASSWORD || DEFAULT_PASSWORD,
  };
  const outcomes = await withRedisGuard(async () => {
    const results = [];
    for (const pair of pairs) {
      results.push(await runFlow(pair, credentials));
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
    comparedSteps: Object.keys(java.steps).filter((step) => step in rust.steps),
    baseUrls: {
      java: { auth: java.baseUrls.auth, uc: java.baseUrls.uc },
      rust: { auth: rust.baseUrls.auth, uc: rust.baseUrls.uc },
    },
    observations: { java: java.observations, rust: rust.observations },
    checks: {
      java: java.checks,
      rust: rust.checks,
    },
    diffs,
  };
  console.log(JSON.stringify(summary, null, 2));
  process.exitCode = match ? 0 : 1;
}

main().catch((error) => {
  console.error('e2e-saved-redirect: ' + (error && error.stack ? error.stack : error));
  process.exit(1);
});

