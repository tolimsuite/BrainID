#!/usr/bin/env node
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
    'Usage: node rust/scripts/e2e-uc-oidc-client.mjs <auth-url> <uc-url>',
    '       node rust/scripts/e2e-uc-oidc-client.mjs <java-auth-url> <java-uc-url> <rust-auth-url> <rust-uc-url>',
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
    if (process.env.BRAINID_E2E_UC_OIDC_DEBUG) {
      const location = step.location && typeof step.location === 'object' ? step.location.pathname : '';
      console.error('e2e-uc-oidc-client:', role || 'server', name, 'status=' + step.httpStatus, location || '');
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
  const baseStep = (response) => ({
    httpStatus: response.httpStatus,
    cookieChanges: response.cookieChanges,
    sessionSlots: sessionCookieSlots(jar.get(SESSION_COOKIE)),
    sessionCookieChanged: response.sessionCookieChanged,
  });
  const jar = new CookieJar();
  const html = { headers: { accept: ACCEPT_HTML } };

  const start = await request(ucBase, jar, 'GET', '/oauth2/authorization/uc', html);
  const startLocation = normalizeLocation(start.location, ucBase, bases);
  const startParams = paramsMap(startLocation);
  const state = start.location ? new URL(start.location, ucBase).searchParams.get('state') : null;
  const nonce = start.location ? new URL(start.location, ucBase).searchParams.get('nonce') : null;
  const challenge = start.location ? new URL(start.location, ucBase).searchParams.get('code_challenge') : null;
  record('ucAuthorize', { ...baseStep(start), location: startLocation });
  check(
    'UC authorization entry redirects to the auth authorize endpoint and sets the UC session slot',
    start.httpStatus === 302 &&
      startLocation?.origin === '<auth>' &&
      startLocation?.pathname === '/oauth2/authorize' &&
      start.cookieChanges.includes(SESSION_COOKIE + ':set') &&
      JSON.stringify(baseStep(start).sessionSlots) === JSON.stringify(['uc']),
    'status=' + start.httpStatus + ' origin=' + startLocation?.origin + ' path=' + startLocation?.pathname + ' slots=' + JSON.stringify(baseStep(start).sessionSlots),
  );
  check(
    'UC authorization request carries PKCE S256, state, nonce, scopes and the registered callback',
    start.httpStatus === 302 &&
      typeof state === 'string' && state.length > 0 &&
      typeof nonce === 'string' && nonce.length > 0 &&
      typeof challenge === 'string' && /^[A-Za-z0-9_-]{43}$/.test(challenge) &&
      startParams.get('response_type')?.join(' ') === 'code' &&
      startParams.get('client_id')?.join(' ') === 'uc' &&
      startParams.get('code_challenge_method')?.join(' ') === 'S256' &&
      (startParams.get('scope') || []).join(' ').split(' ').filter(Boolean).sort().join(' ') === 'email openid phone profile' &&
      startParams.get('redirect_uri')?.join(' ') === '<uc>' + UC_CALLBACK_PATH,
    'params=' + JSON.stringify(startLocation?.params?.map(([key]) => key) || []),
  );
  if (start.httpStatus !== 302 || !start.location) {
    return finish();
  }
  const preLoginCookie = jar.get(SESSION_COOKIE);

  const authorize = await request(authBase, jar, 'GET', start.location, html);
  const authorizeLocation = normalizeLocation(authorize.location, authBase, bases);
  record('authAuthorize', { ...baseStep(authorize), location: authorizeLocation });
  check(
    'auth authorize redirects to /login and adds the auth slot beside the UC session slot',
    authorize.httpStatus === 302 &&
      authorizeLocation?.origin === '<auth>' &&
      authorizeLocation?.pathname === '/login' &&
      authorize.cookieChanges.includes(SESSION_COOKIE + ':set') &&
      JSON.stringify(baseStep(authorize).sessionSlots) === JSON.stringify(['auth', 'uc']),
    'status=' + authorize.httpStatus + ' path=' + authorizeLocation?.pathname + ' slots=' + JSON.stringify(baseStep(authorize).sessionSlots),
  );

  const cookieBeforeSecret = jar.get(SESSION_COOKIE);
  const publicSecret = await request(authBase, jar, 'GET', API + '/public_secret?type=login');
  const loginSecret = publicSecret.body?.result?.secret;
  record('publicSecret', { ...baseStep(publicSecret), body: normalizeBody(publicSecret.body) });
  check(
    'public_secret returns a 32-byte login secret without replacing the saved-request session',
    publicSecret.httpStatus === 200 &&
      typeof loginSecret === 'string' &&
      Buffer.from(loginSecret, 'base64').length === 32 &&
      jar.get(SESSION_COOKIE) === cookieBeforeSecret &&
      !publicSecret.cookieChanges.includes(SESSION_COOKIE + ':set'),
    'status=' + publicSecret.httpStatus + ' sessionChanged=' + (jar.get(SESSION_COOKIE) !== cookieBeforeSecret),
  );
  if (typeof loginSecret !== 'string') {
    return finish();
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
  record('login', { ...baseStep(login), body: normalizeBody(login.body) });
  check(
    'password login succeeds and rotates the auth session and CSRF cookies beside the UC slot',
    login.httpStatus === 200 &&
      login.body?.status === '200' &&
      login.body?.success === true &&
      login.cookieChanges.includes(SESSION_COOKIE + ':set') &&
      login.cookieChanges.includes(CSRF_COOKIE + ':cleared') &&
      login.cookieChanges.includes(CSRF_COOKIE + ':set') &&
      JSON.stringify(baseStep(login).sessionSlots) === JSON.stringify(['auth', 'uc']),
    'status=' + login.httpStatus + ' success=' + login.body?.success + ' slots=' + JSON.stringify(baseStep(login).sessionSlots),
  );
  if (login.httpStatus !== 200 || login.body?.success !== true) {
    observations.loginOutcome = 'rejected';
    return finish();
  }

  const loginContinue = await request(authBase, jar, 'GET', API + '/login/continue');
  const continueLocation = normalizeLocation(loginContinue.location, authBase, bases);
  const continueParams = paramsMap(continueLocation);
  record('loginContinue', { ...baseStep(loginContinue), location: continueLocation });
  check(
    'login/continue redirects to the saved authorization request with its original state and continue marker',
    loginContinue.httpStatus === 302 &&
      continueLocation?.origin === '<auth>' &&
      continueLocation?.pathname === '/oauth2/authorize' &&
      continueParams.has('continue') &&
      continueParams.get('state')?.join(' ') === '<state>' &&
      loginContinue.location !== null &&
      new URL(loginContinue.location, authBase).searchParams.get('state') === state,
    'status=' + loginContinue.httpStatus + ' path=' + continueLocation?.pathname,
  );
  if (loginContinue.httpStatus !== 302 || !loginContinue.location) {
    return finish();
  }

  const grant = await request(authBase, jar, 'GET', loginContinue.location, html);
  const grantLocation = normalizeLocation(grant.location, authBase, bases);
  const grantParams = paramsMap(grantLocation);
  const grantUrl = grant.location ? new URL(grant.location, authBase) : null;
  const code = grantUrl ? grantUrl.searchParams.get('code') : null;
  record('authorizeGrant', { ...baseStep(grant), location: grantLocation });
  check(
    'authenticated authorization redirects to the UC callback with a code and the original state',
    grant.httpStatus === 302 &&
      grantLocation?.origin === '<uc>' &&
      grantLocation?.pathname === UC_CALLBACK_PATH &&
      typeof code === 'string' && code.length > 0 &&
      grantParams.get('state')?.join(' ') === '<state>' &&
      grantUrl?.searchParams.get('state') === state,
    'status=' + grant.httpStatus + ' origin=' + grantLocation?.origin + ' path=' + grantLocation?.pathname,
  );
  if (grant.httpStatus !== 302 || !grant.location || typeof code !== 'string') {
    return finish();
  }

  const callback = await request(ucBase, jar, 'GET', grant.location, html);
  const callbackLocation = normalizeLocation(callback.location, ucBase, bases);
  record('ucCallback', { ...baseStep(callback), location: callbackLocation });
  check(
    'UC callback exchanges the code, establishes the local session and redirects to /',
    callback.httpStatus === 302 &&
      callbackLocation?.origin === '<uc>' &&
      callbackLocation?.pathname === '/' &&
      callback.cookieChanges.includes(SESSION_COOKIE + ':set') &&
      JSON.stringify(baseStep(callback).sessionSlots) === JSON.stringify(['auth', 'uc']),
    'status=' + callback.httpStatus + ' origin=' + callbackLocation?.origin + ' path=' + callbackLocation?.pathname + ' slots=' + JSON.stringify(baseStep(callback).sessionSlots),
  );
  if (callback.httpStatus !== 302) {
    return finish();
  }

  const currentStatus = await request(ucBase, jar, 'GET', API + '/session/current_status');
  record('ucCurrentStatus', { ...baseStep(currentStatus), body: normalizeBody(currentStatus.body) });
  check(
    'UC current_status reports the OIDC login as authenticated',
    currentStatus.httpStatus === 200 && currentStatus.body?.result?.authenticated === true,
    'status=' + currentStatus.httpStatus + ' authenticated=' + currentStatus.body?.result?.authenticated,
  );

  const authStatus = await request(authBase, jar, 'GET', API + '/session/current_status');
  record('authCurrentStatus', { ...baseStep(authStatus), body: normalizeBody(authStatus.body) });
  check(
    'auth current_status is still authenticated through the shared cookie envelope',
    authStatus.httpStatus === 200 && authStatus.body?.result?.authenticated === true,
    'status=' + authStatus.httpStatus + ' authenticated=' + authStatus.body?.result?.authenticated,
  );

  const currentUser = await request(ucBase, jar, 'GET', API + '/session/current_user');
  record('ucCurrentUser', { ...baseStep(currentUser), body: normalizeBody(currentUser.body) });
  const currentUsername = currentUser.body?.result?.username;
  observations.authenticatedUser = currentUsername ?? null;
  check(
    'UC current_user returns the authenticated parsonbyte account',
    currentUser.httpStatus === 200 && currentUsername === credentials.username,
    'status=' + currentUser.httpStatus + ' username=' + currentUsername,
  );

  const staleJar = new CookieJar();
  staleJar.set(SESSION_COOKIE, preLoginCookie);
  const stale = await request(ucBase, staleJar, 'GET', API + '/session/current_user');
  record('staleUcSession', { httpStatus: stale.httpStatus, body: normalizeBody(stale.body) });
  check(
    'the pre-login UC session is rejected after callback session rotation',
    stale.httpStatus === 401,
    'status=' + stale.httpStatus,
  );

  const beforeLogoutCookie = jar.get(SESSION_COOKIE);
  const logout = await request(ucBase, jar, 'POST', API + '/logout');
  const logoutUrlRaw = logout.body?.result?.logoutUrl;
  let logoutLocation = null;
  if (typeof logoutUrlRaw === 'string') {
    try {
      logoutLocation = normalizeLocation(logoutUrlRaw, ucBase, bases);
    } catch {
      logoutLocation = { unparsed: '<unparseable>' };
    }
  }
  const logoutBody = normalizeBody(logout.body);
  if (logoutBody && logoutBody.result && typeof logoutBody.result.logoutUrl === 'string') {
    logoutBody.result.logoutUrl = logoutLocation;
  }
  record('ucLogout', { ...baseStep(logout), body: logoutBody });
  const logoutParams = paramsMap(logoutLocation);
  const idTokenHint =
    typeof logoutUrlRaw === 'string' ? new URL(logoutUrlRaw, ucBase).searchParams.get('id_token_hint') : null;
  check(
    'UC logout returns the auth end-session URL with id_token_hint, client_id and post-logout redirect',
    logout.httpStatus === 200 &&
      logout.body?.success === true &&
      logoutLocation?.origin === '<auth>' &&
      logoutLocation?.pathname === '/connect/logout' &&
      isJwt(idTokenHint) &&
      logoutParams.get('id_token_hint')?.join(' ') === '<id_token_hint>' &&
      logoutParams.get('client_id')?.join(' ') === 'uc' &&
      logoutParams.get('post_logout_redirect_uri')?.join(' ') === '<uc>/',
    'status=' + logout.httpStatus + ' origin=' + logoutLocation?.origin + ' path=' + logoutLocation?.pathname,
  );
  check(
    'UC logout invalidates the local session, rotates the anonymous UC slot and keeps the auth slot',
    JSON.stringify(baseStep(logout).sessionSlots) === JSON.stringify(['auth', 'uc']) &&
      baseStep(logout).sessionCookieChanged === true &&
      logout.cookieChanges.includes(CSRF_COOKIE + ':cleared'),
    'slots=' + JSON.stringify(baseStep(logout).sessionSlots) + ' changed=' + baseStep(logout).sessionCookieChanged,
  );
  if (typeof logoutUrlRaw !== 'string') {
    return finish();
  }

  const authLogout = await request(authBase, jar, 'GET', logoutUrlRaw, html);
  const authLogoutLocation = normalizeLocation(authLogout.location, authBase, bases);
  record('authLogout', { ...baseStep(authLogout), location: authLogoutLocation, body: normalizeBody(authLogout.body) });
  check(
    'the auth end-session URL redirects back to the UC post-logout URI',
    authLogout.httpStatus === 302 &&
      authLogoutLocation?.origin === '<uc>' &&
      authLogoutLocation?.pathname === '/',
    'status=' + authLogout.httpStatus + ' origin=' + authLogoutLocation?.origin + ' path=' + authLogoutLocation?.pathname,
  );
  check(
    'auth logout removes only the auth slot and keeps the UC slot in the shared cookie',
    JSON.stringify(baseStep(authLogout).sessionSlots) === JSON.stringify(['uc']) &&
      baseStep(authLogout).sessionCookieChanged === true,
    'slots=' + JSON.stringify(baseStep(authLogout).sessionSlots) + ' changed=' + baseStep(authLogout).sessionCookieChanged,
  );

  const ucStatusAfter = await request(ucBase, jar, 'GET', API + '/session/current_status');
  record('ucCurrentStatusAfterLogout', { ...baseStep(ucStatusAfter), body: normalizeBody(ucStatusAfter.body) });
  check(
    'UC current_status is anonymous after the logout chain',
    ucStatusAfter.httpStatus === 200 && ucStatusAfter.body?.result?.authenticated === false,
    'status=' + ucStatusAfter.httpStatus + ' authenticated=' + ucStatusAfter.body?.result?.authenticated,
  );

  const ucUserAfter = await request(ucBase, jar, 'GET', API + '/session/current_user');
  record('ucCurrentUserAfterLogout', { ...baseStep(ucUserAfter), body: normalizeBody(ucUserAfter.body) });
  check(
    'UC current_user is unauthorized after the logout chain',
    ucUserAfter.httpStatus === 401,
    'status=' + ucUserAfter.httpStatus,
  );

  const authStatusAfter = await request(authBase, jar, 'GET', API + '/session/current_status');
  record('authCurrentStatusAfterLogout', { ...baseStep(authStatusAfter), body: normalizeBody(authStatusAfter.body) });
  check(
    'auth current_status is anonymous after the logout chain',
    authStatusAfter.httpStatus === 200 && authStatusAfter.body?.result?.authenticated === false,
    'status=' + authStatusAfter.httpStatus + ' authenticated=' + authStatusAfter.body?.result?.authenticated,
  );

  const oldJar = new CookieJar();
  oldJar.set(SESSION_COOKIE, beforeLogoutCookie);
  const oldUcUser = await request(ucBase, oldJar, 'GET', API + '/session/current_user');
  const oldAuthStatus = await request(authBase, oldJar, 'GET', API + '/session/current_status');
  record('preLogoutSessionReplay', {
    ucHttpStatus: oldUcUser.httpStatus,
    authBody: normalizeBody(oldAuthStatus.body),
  });
  check(
    'the pre-logout session cookie is rejected by UC and auth after the logout chain',
    oldUcUser.httpStatus === 401 && oldAuthStatus.body?.result?.authenticated === false,
    'ucStatus=' + oldUcUser.httpStatus + ' authAuthenticated=' + oldAuthStatus.body?.result?.authenticated,
  );
  observations.logoutChain = 'uc-logout -> auth-connect-logout -> uc/';
  return finish();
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
      'e2e-uc-oidc-client: Redis guard unavailable (' +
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
    console.error('e2e-uc-oidc-client: Redis guard failed (' + error.message + '); continuing without it');
    return run();
  }
  try {
    return await run();
  } finally {
    try {
      await restoreCounters(client, snapshot);
    } catch (error) {
      console.error('e2e-uc-oidc-client: restoring Redis counters failed: ' + error.message);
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
  console.error('e2e-uc-oidc-client: ' + (error && error.stack ? error.stack : error));
  process.exit(1);
});
