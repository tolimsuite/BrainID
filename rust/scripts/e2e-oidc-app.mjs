#!/usr/bin/env node
// Java-vs-Rust end-to-end verification of the remaining OIDC surfaces:
// app-scoped OIDC endpoints, RFC 8628 device flow, password grant and implicit response types.
//
// Usage:
//   node rust/scripts/e2e-oidc-app.mjs <base-url>
//   node rust/scripts/e2e-oidc-app.mjs <java-base-url> <rust-base-url>
//
// Prerequisites: seed the temporary fixture app first with
//   node rust/scripts/e2e-oidc-app-seed.mjs
// and remove it afterwards with
//   node rust/scripts/e2e-oidc-app-seed.mjs --cleanup
// Both auth servers must share PostgreSQL/Redis with the seeded row and must be started with
// BRAINID_SERVER_UCPUBLICBASEURL / BRAINID_SERVER_MGTPUBLICBASEURL set.
//
// The script logs in once per server through the real encrypted password login chain. Java's
// app-scoped authorize endpoint checks the session user's applications list, so after login the
// script grants the fixture app on the Spring Session hash in Redis (the same state a UC login
// session carries); without Redis the positive authorize/implicit flows cannot run. It also
// clears the fixture client's device-consent key before each server run so both runs show the
// consent page, and snapshots/restores the login rate-limit counters. No secret, token, cookie
// value, authorization code or device code is printed.
//
// Environment:
//   BRAINID_E2E_ADMIN_USERNAME / BRAINID_E2E_ADMIN_PASSWORD (defaults as in e2e-auth-login.mjs)
//   BRAINID_E2E_REDIS_HOST/PORT/DB/PASSWORD (defaults localhost/6379/9)
//   BRAINID_E2E_OIDC_DEBUG=1 prints step names and statuses only.

import crypto from 'node:crypto';
import net from 'node:net';
import { FIXTURE } from './e2e-oidc-app-fixture.mjs';

const API = '/apis/brainid.tolim.cn/v1';
const AUTHORIZE_BASE = API + '/authorize/' + FIXTURE.appCode;
const CSRF_COOKIE = '__Host-Csrf-Cookie-9gw1t3s3';
const SESSION_COOKIE = '__Secure-Session-Cookie-44wiygwj';
const DEFAULT_USERNAME = 'parsonbyte';
const DEFAULT_PASSWORD = 'Brainid@2026';
const DEVICE_GRANT = 'urn:ietf:params:oauth:grant-type:device_code';
const GUARD_PATTERNS = ['brainid:auth:login_failure:*', 'brainid:rate_limit:login:*'];
const CONSENT_PATTERN = 'brainid:token:consent:' + FIXTURE.appId + ':*';

function usage() {
  return [
    'Usage: node rust/scripts/e2e-oidc-app.mjs <base-url>',
    '       node rust/scripts/e2e-oidc-app.mjs <java-base-url> <rust-base-url>',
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

async function request(baseUrl, jar, method, path, options = {}) {
  const headers = {
    accept: 'application/json, text/plain, */*',
    ...(options.headers || {}),
  };
  const cookieHeader = jar.header();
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
    text,
    cookieChanges,
  };
}

function basicAuth(clientId, secret) {
  return 'Basic ' + Buffer.from(clientId + ':' + secret).toString('base64');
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

function replaceBase(value, baseUrl) {
  if (typeof value === 'string') {
    return value.split(baseUrl).join('<base>');
  }
  if (Array.isArray(value)) {
    return value.map((entry) => replaceBase(entry, baseUrl));
  }
  if (value && typeof value === 'object') {
    const result = {};
    for (const key of Object.keys(value)) {
      result[key] = replaceBase(value[key], baseUrl);
    }
    return result;
  }
  return value;
}

function sortedScopes(value) {
  return [...new Set(String(value || '').split(/\s+/).filter(Boolean))].sort();
}

function sortedScopeList(value) {
  return Array.isArray(value) ? [...new Set(value)].sort() : sortedScopes(value);
}

function sortedParams(url) {
  return [...url.searchParams.entries()]
    .filter(([key]) => key !== 'error_description' && key !== 'error_uri')
    .sort(([left], [right]) => left.localeCompare(right));
}

/** Normalized redirect target: own origin becomes <base>, query order is ignored. */
function normalizeLocation(location, baseUrl, options = {}) {
  if (!location) {
    return null;
  }
  let url;
  try {
    url = new URL(location, baseUrl);
  } catch {
    return { unparsed: replaceBase(location, baseUrl) };
  }
  const ownOrigin = url.origin === new URL(baseUrl).origin;
  let params = sortedParams(url);
  if (options.codePlaceholder) {
    params = params.map(([key, value]) => (key === 'code' ? [key, '<authorization_code>'] : [key, value]));
  }
  return {
    origin: ownOrigin ? '<base>' : url.origin,
    pathname: url.pathname,
    params,
  };
}

function decodeJwt(token) {
  if (typeof token !== 'string') {
    throw new Error('token is missing');
  }
  const parts = token.split('.');
  if (parts.length !== 3) {
    throw new Error('token is not a compact JWS');
  }
  return {
    header: JSON.parse(Buffer.from(parts[0], 'base64url').toString('utf8')),
    claims: JSON.parse(Buffer.from(parts[1], 'base64url').toString('utf8')),
    signingInput: parts[0] + '.' + parts[1],
    signature: Buffer.from(parts[2], 'base64url'),
  };
}

function verifyJwtSignature(token, jwk) {
  try {
    const decoded = decodeJwt(token);
    const publicKey = crypto.createPublicKey({
      key: { kty: jwk.kty, n: jwk.n, e: jwk.e },
      format: 'jwk',
    });
    return crypto.verify('RSA-SHA256', Buffer.from(decoded.signingInput), publicKey, decoded.signature);
  } catch {
    return false;
  }
}

function normalizeJwt(token, baseUrl, nonce, kind) {
  const { header, claims } = decodeJwt(token);
  const normalized = {};
  for (const [key, value] of Object.entries(claims)) {
    if (key === 'iss') {
      normalized[key] = replaceBase(value, baseUrl);
    } else if (key === 'iat') {
      normalized[key] = '<issued_at>';
    } else if (key === 'exp') {
      normalized[key] = { lifetime: value - claims.iat };
    } else if (key === 'nbf') {
      normalized[key] = { offset: value - claims.iat };
    } else if (key === 'auth_time') {
      normalized[key] = '<auth_time>';
    } else if (key === 'jti') {
      normalized[key] = '<jti>';
    } else if (key === 'sid') {
      normalized[key] = '<sid>';
    } else if (key === 'nonce') {
      normalized[key] = value === nonce ? '<nonce>' : value;
    } else if (key === 'scope') {
      normalized[key] = Array.isArray(value) ? [...value].sort() : sortedScopes(value);
    } else if (key === 'updated_at') {
      normalized[key] =
        typeof value === 'string' && /^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}$/.test(value)
          ? '<timestamp>'
          : value;
    } else {
      normalized[key] = value;
    }
  }
  const normalizedHeader = { alg: header.alg, kid: header.kid };
  return { kind, header: normalizedHeader, claims: normalized };
}

function normalizeTokenResponse(body, baseUrl, nonce) {
  const normalized = {
    keys: Object.keys(body).sort(),
    token_type: body.token_type,
    scope: sortedScopes(body.scope),
    // Java computes expires_in from Instant.now() to the issued-at second boundary, so a
    // 1200s lifetime is reported as 1199 or 1200 depending on sub-second timing.
    expires_in_minutes: Math.round(body.expires_in / 60),
    refresh_token: {
      present: typeof body.refresh_token === 'string' && body.refresh_token.length > 0,
      opaque: typeof body.refresh_token === 'string' && !body.refresh_token.includes('.'),
    },
  };
  if (typeof body.access_token === 'string') {
    normalized.access_token = normalizeJwt(body.access_token, baseUrl, nonce, 'access');
  } else {
    normalized.access_token = null;
  }
  if (typeof body.id_token === 'string') {
    normalized.id_token = normalizeJwt(body.id_token, baseUrl, nonce, 'id');
  } else {
    normalized.id_token = null;
  }
  return normalized;
}

function normalizeIntrospection(body, baseUrl) {
  const normalized = { ...body };
  if (typeof normalized.scope === 'string') {
    normalized.scope = sortedScopes(normalized.scope);
  }
  if (typeof normalized.iss === 'string') {
    normalized.iss = replaceBase(normalized.iss, baseUrl);
  }
  if (typeof normalized.aud === 'string') {
    normalized.aud = [normalized.aud];
  }
  if (typeof normalized.iat === 'number') {
    normalized.iat = '<issued_at>';
  }
  if (typeof normalized.jti === 'string') {
    normalized.jti = '<jti>';
  }
  if (typeof normalized.exp === 'number' && typeof body.iat === 'number') {
    normalized.expires_in_seconds = normalized.exp - body.iat;
    delete normalized.exp;
  }
  if (typeof normalized.nbf === 'number' && typeof body.iat === 'number') {
    normalized.nbf_offset_seconds = normalized.nbf - body.iat;
    delete normalized.nbf;
  }
  return normalized;
}

function normalizeUserinfo(body) {
  if (body === null || body === undefined) {
    return body;
  }
  const normalized = { ...body };
  if (typeof normalized.updated_at === 'string') {
    normalized.updated_at = '<timestamp>';
  }
  return normalized;
}

function parseFragmentLocation(location, baseUrl) {
  if (!location) {
    return null;
  }
  let url;
  try {
    url = new URL(location, baseUrl);
  } catch {
    return { unparsed: replaceBase(location, baseUrl) };
  }
  const ownOrigin = url.origin === new URL(baseUrl).origin;
  const fragment = url.hash.startsWith('#') ? url.hash.slice(1) : url.hash;
  const pairs = [...new URLSearchParams(fragment).entries()].sort(([left], [right]) =>
    left.localeCompare(right),
  );
  return {
    origin: ownOrigin ? '<base>' : url.origin,
    pathname: url.pathname,
    fragment: Object.fromEntries(pairs),
  };
}

function normalizeImplicitFragment(location, baseUrl, nonce) {
  const parsed = parseFragmentLocation(location, baseUrl);
  if (!parsed || parsed.unparsed !== undefined) {
    return parsed;
  }
  const fragment = parsed.fragment;
  const normalized = {
    origin: parsed.origin,
    pathname: parsed.pathname,
    params: {},
  };
  for (const [key, value] of Object.entries(fragment)) {
    if (key === 'access_token' || key === 'id_token') {
      normalized.params[key] = normalizeJwt(value, baseUrl, nonce, key === 'id_token' ? 'id' : 'access');
    } else if (key === 'scope') {
      normalized.params[key] = sortedScopes(value);
    } else if (key === 'expires_in') {
      normalized.params[key] = Math.round(Number(value) / 60);
    } else {
      normalized.params[key] = value;
    }
  }
  return normalized;
}

function sessionIdFromCookie(value) {
  if (typeof value !== 'string' || !value.startsWith('v1.')) {
    return null;
  }
  let decoded;
  try {
    decoded = Buffer.from(value.slice(3), 'base64url').toString('utf8');
  } catch {
    return null;
  }
  for (const part of decoded.split('&')) {
    const index = part.indexOf('=');
    if (index > 0 && part.slice(0, index) === 'auth') {
      return part.slice(index + 1);
    }
  }
  return null;
}

function parseConsentPage(html, baseUrl) {
  const hidden = (name) => {
    const match = html.match(new RegExp('name="' + name + '"[^>]*value="([^"]*)"'));
    return match ? match[1] : null;
  };
  const scopes = [];
  const scopePattern = /name="scope"[^>]*value="([^"]+)"/g;
  for (const match of html.matchAll(scopePattern)) {
    scopes.push(match[1]);
  }
  const actionMatch = html.match(/action="([^"]+)"/);
  let actionPath = null;
  if (actionMatch) {
    try {
      actionPath = new URL(actionMatch[1].replaceAll('&amp;', '&'), baseUrl).pathname;
    } catch {
      actionPath = null;
    }
  }
  return {
    actionPath,
    hiddenNames: ['client_id', 'state', 'user_code'].filter((name) => hidden(name) !== null).sort(),
    clientId: hidden('client_id'),
    state: hidden('state'),
    userCode: hidden('user_code'),
    scopes: [...new Set(scopes)].sort(),
    hasConsentForm: /name="consent_form"|method="post"/i.test(html),
  };
}

async function runFlow(baseUrl, credentials, options, redis, compare) {
  const steps = {};
  const checks = [];
  const deviceSteps = {};
  const deviceChecks = [];
  const observations = {};
  const check = (name, ok, detail) => {
    checks.push(ok ? { name, ok: true } : { name, ok: false, detail });
  };
  const checkDevice = (name, ok, detail) => {
    deviceChecks.push(ok ? { name, ok: true } : { name, ok: false, detail });
  };
  const record = (name, step) => {
    steps[name] = step;
    if (process.env.BRAINID_E2E_OIDC_DEBUG) {
      console.error('e2e-oidc-app:', baseUrl, name, 'status=' + step.httpStatus);
    }
  };
  const recordDevice = (name, step) => {
    deviceSteps[name] = step;
    if (process.env.BRAINID_E2E_OIDC_DEBUG) {
      console.error('e2e-oidc-app:', baseUrl, name, 'status=' + step.httpStatus);
    }
  };
  const common = (response) => ({ httpStatus: response.httpStatus });
  const authHeader = basicAuth(FIXTURE.clientId, FIXTURE.clientSecret);
  const appIssuer = baseUrl + AUTHORIZE_BASE + '/oidc';
  const userJar = new CookieJar();
  const clientJar = new CookieJar();

  const finish = () => {
    const failures = checks.filter((entry) => !entry.ok);
    const deviceFailures = deviceChecks.filter((entry) => !entry.ok);
    return {
      baseUrl,
      passed: failures.length === 0 && (compare ? true : deviceFailures.length === 0),
      devicePassed: deviceFailures.length === 0,
      observations,
      steps,
      deviceSteps,
      checks: { total: checks.length, passed: checks.length - failures.length, failures },
      deviceChecks: {
        total: deviceChecks.length,
        passed: deviceChecks.length - deviceFailures.length,
        failures: deviceFailures,
      },
    };
  };

  // 1. App-scoped discovery
  const discovery = await request(
    baseUrl,
    clientJar,
    'GET',
    AUTHORIZE_BASE + '/oidc/.well-known/openid-configuration',
  );
  record('appDiscovery', {
    ...common(discovery),
    body: replaceBase(discovery.body, baseUrl),
  });
  check(
    'app-scoped discovery answers 200 with the per-app issuer and endpoint URLs',
    discovery.httpStatus === 200 &&
      discovery.body?.issuer === appIssuer &&
      discovery.body?.authorization_endpoint === baseUrl + AUTHORIZE_BASE + '/oauth2/auth' &&
      discovery.body?.token_endpoint === baseUrl + AUTHORIZE_BASE + '/oauth2/token' &&
      discovery.body?.jwks_uri === baseUrl + AUTHORIZE_BASE + '/oidc/jwks' &&
      discovery.body?.userinfo_endpoint === baseUrl + AUTHORIZE_BASE + '/oauth2/userinfo' &&
      discovery.body?.introspection_endpoint === baseUrl + AUTHORIZE_BASE + '/oauth2/introspect' &&
      discovery.body?.revocation_endpoint === baseUrl + AUTHORIZE_BASE + '/oauth2/revoke' &&
      discovery.body?.end_session_endpoint === baseUrl + AUTHORIZE_BASE + '/oidc/connect/logout',
    'status=' + discovery.httpStatus + ' issuer=' + (discovery.body && discovery.body.issuer),
  );

  // 2. App-scoped JWKS
  const jwks = await request(baseUrl, clientJar, 'GET', AUTHORIZE_BASE + '/oidc/jwks');
  record('appJwks', { ...common(jwks), body: jwks.body });
  const jwk = jwks.body?.keys?.[0] || null;
  check(
    'app-scoped JWKS returns the fixture RSA public key without private components',
    jwks.httpStatus === 200 &&
      Array.isArray(jwks.body?.keys) &&
      jwks.body.keys.length === 1 &&
      jwk.kty === 'RSA' &&
      jwk.kid === FIXTURE.certId &&
      typeof jwk.n === 'string' &&
      typeof jwk.e === 'string' &&
      jwk.d === undefined &&
      jwk.p === undefined &&
      jwk.q === undefined,
    'status=' + jwks.httpStatus,
  );

  // 3. Login through the real password chain, then grant the fixture app on the session
  const publicSecret = await request(baseUrl, userJar, 'GET', API + '/public_secret?type=login');
  const loginSecret = publicSecret.body?.result?.secret;
  check(
    'public_secret issues a 32-byte login secret for the session',
    publicSecret.httpStatus === 200 &&
      typeof loginSecret === 'string' &&
      Buffer.from(loginSecret, 'base64').length === 32,
    'status=' + publicSecret.httpStatus,
  );
  if (typeof loginSecret !== 'string') {
    return finish();
  }
  const loginForm = new URLSearchParams({
    username: credentials.username,
    password: encryptPassword(credentials.password, loginSecret),
    'remember-me': 'false',
  });
  const login = await request(baseUrl, userJar, 'POST', API + '/login', {
    headers: { 'content-type': 'application/x-www-form-urlencoded' },
    body: loginForm.toString(),
  });
  record('appLogin', { ...common(login), body: normalizeBody(login.body) });
  check(
    'password login succeeds for the app-scoped OIDC session',
    login.httpStatus === 200 && login.body?.success === true,
    'status=' + login.httpStatus,
  );
  if (login.httpStatus !== 200 || login.body?.success !== true) {
    return finish();
  }
  const sessionId = sessionIdFromCookie(userJar.get(SESSION_COOKIE));
  let sessionPatch = 'no-session-id';
  if (sessionId) {
    sessionPatch = await grantFixtureAppToSession(redis, sessionId);
  }
  observations.sessionPatch = sessionPatch;
  check(
    'the authenticated session can be granted the fixture application for app-scoped authorize',
    sessionPatch === 'patched' || sessionPatch === 'auth-session-without-application-list',
    'patch=' + sessionPatch,
  );

  // 4. App-scoped authorization code flow
  const codeState = options.state + '-code';
  const codeNonce = options.nonce + '-code';
  const codeQuery = new URLSearchParams({
    response_type: 'code',
    client_id: FIXTURE.clientId,
    redirect_uri: FIXTURE.redirectUri,
    scope: FIXTURE.requestedScope,
    state: codeState,
    nonce: codeNonce,
  });
  const authorize = await request(
    baseUrl,
    userJar,
    'GET',
    AUTHORIZE_BASE + '/oauth2/auth?' + codeQuery.toString(),
    { headers: { accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8' } },
  );
  const authorizeLocation = normalizeLocation(authorize.location, baseUrl, { codePlaceholder: true });
  record('appAuthorizeCode', { ...common(authorize), location: authorizeLocation });
  let code = null;
  let authorizedUrl = null;
  try {
    authorizedUrl = authorize.location ? new URL(authorize.location, baseUrl) : null;
    code = authorizedUrl ? authorizedUrl.searchParams.get('code') : null;
  } catch {
    code = null;
  }
  check(
    'authenticated app-scoped authorize redirects to the registered redirect URI with a code and state',
    authorize.httpStatus === 302 &&
      authorizedUrl !== null &&
      authorizedUrl.origin === new URL(FIXTURE.redirectUri).origin &&
      authorizedUrl.pathname === new URL(FIXTURE.redirectUri).pathname &&
      authorizedUrl.searchParams.get('state') === codeState &&
      typeof code === 'string' &&
      code.length > 0,
    'status=' + authorize.httpStatus,
  );
  if (typeof code !== 'string') {
    return finish();
  }

  const codeToken = await request(baseUrl, clientJar, 'POST', AUTHORIZE_BASE + '/oauth2/token', {
    headers: { authorization: authHeader, accept: 'application/json' },
    body: new URLSearchParams({
      grant_type: 'authorization_code',
      code,
      redirect_uri: FIXTURE.redirectUri,
    }).toString(),
  });
  const codeTokens = codeToken.body || {};
  record('appTokenCode', {
    ...common(codeToken),
    body:
      typeof codeTokens.access_token === 'string' && typeof codeTokens.id_token === 'string'
        ? normalizeTokenResponse(codeTokens, baseUrl, codeNonce)
        : normalizeBody(codeToken.body),
  });
  check(
    'app-scoped token exchange answers 200 with access, ID and refresh tokens and requested scope',
    codeToken.httpStatus === 200 &&
      typeof codeTokens.access_token === 'string' &&
      typeof codeTokens.id_token === 'string' &&
      typeof codeTokens.refresh_token === 'string' &&
      codeTokens.token_type === 'Bearer' &&
      Math.abs(codeTokens.expires_in - FIXTURE.accessTokenTtlSeconds) <= 2 &&
      sortedScopes(codeTokens.scope).join(' ') === sortedScopes(FIXTURE.requestedScope).join(' '),
    'status=' + codeToken.httpStatus + ' error=' + (codeTokens.error || ''),
  );
  if (codeToken.httpStatus !== 200 || typeof codeTokens.access_token !== 'string' || typeof codeTokens.id_token !== 'string') {
    return finish();
  }
  const codeAccess = decodeJwt(codeTokens.access_token);
  const codeId = decodeJwt(codeTokens.id_token);
  observations.codeAccessTokenLifetime = codeAccess.claims.exp - codeAccess.claims.iat;
  observations.codeIdTokenLifetime = codeId.claims.exp - codeId.claims.iat;
  observations.codeTokenKidMatchesJwks = codeAccess.header.kid === FIXTURE.certId && codeId.header.kid === FIXTURE.certId;
  check(
    'app-scoped access token claims use the per-app issuer, client audience and configured lifetime',
    codeAccess.header.alg === 'RS256' &&
      codeAccess.header.kid === FIXTURE.certId &&
      codeAccess.claims.iss === appIssuer &&
      codeAccess.claims.aud === FIXTURE.clientId &&
      codeAccess.claims.sub === credentials.username &&
      codeAccess.claims.exp - codeAccess.claims.iat === FIXTURE.accessTokenTtlSeconds &&
      Array.isArray(codeAccess.claims.scope) &&
      [...codeAccess.claims.scope].sort().join(' ') === sortedScopes(FIXTURE.requestedScope).join(' ') &&
      typeof codeAccess.claims.jti === 'string',
    'status=' + codeToken.httpStatus,
  );
  check(
    'app-scoped ID token has the configured lifetime, nonce, audience and session claims',
    codeId.header.alg === 'RS256' &&
      codeId.header.kid === FIXTURE.certId &&
      codeId.claims.iss === appIssuer &&
      typeof codeId.claims.sub === 'string' &&
      codeId.claims.sub.length > 0 &&
      codeId.claims.aud === FIXTURE.clientId &&
      codeId.claims.azp === FIXTURE.clientId &&
      codeId.claims.nonce === codeNonce &&
      codeId.claims.exp - codeId.claims.iat === FIXTURE.idTokenTtlSeconds &&
      typeof codeId.claims.auth_time === 'number' &&
      codeId.claims.auth_time <= codeId.claims.iat &&
      codeId.claims.iat - codeId.claims.auth_time <= 300 &&
      typeof codeId.claims.sid === 'string',
    'nonceMatches=' + (codeId.claims.nonce === codeNonce) + ' lifetime=' + (codeId.claims.exp - codeId.claims.iat),
  );
  check(
    'app-scoped access and ID tokens verify against the app-scoped JWKS public key',
    verifyJwtSignature(codeTokens.access_token, jwk) && verifyJwtSignature(codeTokens.id_token, jwk),
  );

  // 5. App-scoped userinfo
  const userinfo = await request(baseUrl, clientJar, 'GET', AUTHORIZE_BASE + '/oauth2/userinfo', {
    headers: { authorization: 'Bearer ' + codeTokens.access_token },
  });
  record('appUserinfo', {
    ...common(userinfo),
    body: normalizeUserinfo(userinfo.body),
  });
  check(
    'app-scoped userinfo returns the scoped profile claims for the bearer token',
    userinfo.httpStatus === 200 &&
      userinfo.body?.sub === codeId.claims.sub &&
      userinfo.body?.preferred_username === credentials.username &&
      typeof userinfo.body?.email_verified === 'boolean' &&
      typeof userinfo.body?.phone_number_verified === 'boolean' &&
      Object.prototype.hasOwnProperty.call(userinfo.body || {}, 'picture') &&
      userinfo.body?.picture === null,
    'status=' + userinfo.httpStatus,
  );

  // 6. App-scoped introspection and revocation
  const introspect = await request(baseUrl, clientJar, 'POST', AUTHORIZE_BASE + '/oauth2/introspect', {
    headers: { authorization: authHeader },
    body: new URLSearchParams({ token: codeTokens.access_token }).toString(),
  });
  record('appIntrospectAccess', {
    ...common(introspect),
    body: introspect.body ? normalizeIntrospection(introspect.body, baseUrl) : null,
  });
  check(
    'app-scoped access-token introspection is active with subject, audience, scope and lifetime',
    introspect.httpStatus === 200 &&
      introspect.body?.active === true &&
      introspect.body?.sub === codeAccess.claims.sub &&
      JSON.stringify(introspect.body?.aud) === JSON.stringify([FIXTURE.clientId]) &&
      sortedScopes(introspect.body?.scope).join(' ') === sortedScopes(FIXTURE.requestedScope).join(' ') &&
      introspect.body?.client_id === FIXTURE.clientId &&
      introspect.body?.token_type === 'Bearer' &&
      introspect.body?.jti === codeAccess.claims.jti &&
      introspect.body?.exp === codeAccess.claims.exp &&
      introspect.body?.iat === codeAccess.claims.iat,
    'status=' + introspect.httpStatus + ' active=' + introspect.body?.active,
  );
  const revoke = await request(baseUrl, clientJar, 'POST', AUTHORIZE_BASE + '/oauth2/revoke', {
    headers: { authorization: authHeader },
    body: new URLSearchParams({ token: codeTokens.access_token }).toString(),
  });
  record('appRevoke', {
    ...common(revoke),
    body: revoke.text === '' ? null : normalizeBody(revoke.body),
  });
  check(
    'app-scoped revocation answers 200 with an empty body',
    revoke.httpStatus === 200 && revoke.text === '',
    'status=' + revoke.httpStatus,
  );
  const introspectAfterRevoke = await request(baseUrl, clientJar, 'POST', AUTHORIZE_BASE + '/oauth2/introspect', {
    headers: { authorization: authHeader },
    body: new URLSearchParams({ token: codeTokens.access_token }).toString(),
  });
  record('appIntrospectAfterRevoke', {
    ...common(introspectAfterRevoke),
    body: introspectAfterRevoke.body,
  });
  const userinfoAfterRevoke = await request(baseUrl, clientJar, 'GET', AUTHORIZE_BASE + '/oauth2/userinfo', {
    headers: { authorization: 'Bearer ' + codeTokens.access_token },
  });
  record('appUserinfoAfterRevoke', {
    ...common(userinfoAfterRevoke),
    body: userinfoAfterRevoke.body,
  });
  check(
    'revoked app-scoped access token is inactive and userinfo rejects it with invalid_token plus the OIDC FAQ error URI',
    introspectAfterRevoke.httpStatus === 200 &&
      introspectAfterRevoke.body?.active === false &&
      userinfoAfterRevoke.httpStatus === 401 &&
      userinfoAfterRevoke.body?.error === 'invalid_token' &&
      userinfoAfterRevoke.body?.error_uri === 'https://brainid.tolim.cn/docs/application/oidc/faq' &&
      Object.keys(userinfoAfterRevoke.body || {}).sort().join(',') === 'error,error_uri',
    'introspectActive=' + introspectAfterRevoke.body?.active,
  );

  // 7. Password grant at the app-scoped token endpoint
  const passwordResponse = await request(baseUrl, clientJar, 'POST', AUTHORIZE_BASE + '/oauth2/token', {
    headers: { authorization: authHeader, accept: 'application/json' },
    body: new URLSearchParams({
      grant_type: 'password',
      username: credentials.username,
      password: credentials.password,
      scope: 'openid profile email',
    }).toString(),
  });
  const passwordTokens = passwordResponse.body || {};
  record('appPasswordGrant', {
    ...common(passwordResponse),
    body:
      typeof passwordTokens.access_token === 'string' && typeof passwordTokens.id_token === 'string'
        ? normalizeTokenResponse(passwordTokens, baseUrl, '')
        : normalizeBody(passwordResponse.body),
  });
  check(
    'app-scoped password grant answers 200 with access, ID and refresh tokens',
    passwordResponse.httpStatus === 200 &&
      typeof passwordTokens.access_token === 'string' &&
      typeof passwordTokens.id_token === 'string' &&
      typeof passwordTokens.refresh_token === 'string' &&
      passwordTokens.token_type === 'Bearer' &&
      sortedScopes(passwordTokens.scope).join(' ') === sortedScopes('openid profile email').join(' '),
    'status=' + passwordResponse.httpStatus + ' error=' + (passwordTokens.error || ''),
  );
  if (passwordResponse.httpStatus === 200 && typeof passwordTokens.access_token === 'string' && typeof passwordTokens.id_token === 'string') {
    const passwordAccess = decodeJwt(passwordTokens.access_token);
    const passwordId = decodeJwt(passwordTokens.id_token);
    observations.passwordAccessTokenLifetime = passwordAccess.claims.exp - passwordAccess.claims.iat;
    observations.passwordIdTokenLifetime = passwordId.claims.exp - passwordId.claims.iat;
    check(
      'password-grant access and ID tokens carry the app issuer, configured lifetimes and no authorization-code nonce',
      passwordAccess.claims.iss === appIssuer &&
        passwordAccess.claims.aud === FIXTURE.clientId &&
        passwordAccess.claims.sub === credentials.username &&
        passwordAccess.claims.exp - passwordAccess.claims.iat === FIXTURE.accessTokenTtlSeconds &&
        sortedScopeList(passwordAccess.claims.scope).join(' ') === sortedScopes('openid profile email').join(' ') &&
        passwordId.claims.iss === appIssuer &&
        passwordId.claims.aud === FIXTURE.clientId &&
        passwordId.claims.exp - passwordId.claims.iat === FIXTURE.idTokenTtlSeconds &&
        passwordId.claims.nonce === undefined &&
        verifyJwtSignature(passwordTokens.access_token, jwk) &&
        verifyJwtSignature(passwordTokens.id_token, jwk),
      'accessLifetime=' + (passwordAccess.claims.exp - passwordAccess.claims.iat) + ' idLifetime=' + (passwordId.claims.exp - passwordId.claims.iat),
    );
  }
  const passwordWrong = await request(baseUrl, clientJar, 'POST', AUTHORIZE_BASE + '/oauth2/token', {
    headers: { authorization: authHeader, accept: 'application/json' },
    body: new URLSearchParams({
      grant_type: 'password',
      username: credentials.username,
      password: 'wrong-' + credentials.password,
      scope: 'openid',
    }).toString(),
  });
  record('appPasswordWrong', {
    ...common(passwordWrong),
    error: passwordWrong.body?.error || null,
  });
  check(
    'app-scoped password grant with a wrong password answers 400 invalid_grant',
    passwordWrong.httpStatus === 400 && passwordWrong.body?.error === 'invalid_grant',
    'status=' + passwordWrong.httpStatus + ' error=' + (passwordWrong.body?.error || ''),
  );

  // 8. Implicit response_type=token (fragment redirect)
  const implicitState = options.state + '-implicit-token';
  const implicitNonce = options.nonce + '-implicit';
  const implicitTokenQuery = new URLSearchParams({
    response_type: 'token',
    client_id: FIXTURE.clientId,
    redirect_uri: FIXTURE.redirectUri,
    scope: 'openid profile email',
    state: implicitState,
    nonce: implicitNonce,
  });
  const implicitToken = await request(
    baseUrl,
    userJar,
    'GET',
    AUTHORIZE_BASE + '/oauth2/auth?' + implicitTokenQuery.toString(),
    { headers: { accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8' } },
  );
  record('appImplicitToken', {
    ...common(implicitToken),
    location: normalizeImplicitFragment(implicitToken.location, baseUrl, implicitNonce),
  });
  const implicitTokenFragment = parseFragmentLocation(implicitToken.location, baseUrl)?.fragment || {};
  check(
    'implicit response_type=token redirects to the fragment with a valid access token and state',
    implicitToken.httpStatus === 302 &&
      typeof implicitTokenFragment.access_token === 'string' &&
      implicitTokenFragment.state === implicitState &&
      implicitTokenFragment.token_type === 'Bearer' &&
      Math.abs(Number(implicitTokenFragment.expires_in) - FIXTURE.accessTokenTtlSeconds) <= 2 &&
      verifyJwtSignature(implicitTokenFragment.access_token, jwk),
    'status=' + implicitToken.httpStatus,
  );
  if (typeof implicitTokenFragment.access_token === 'string') {
    const implicitAccess = decodeJwt(implicitTokenFragment.access_token);
    observations.implicitAccessTokenLifetime = implicitAccess.claims.exp - implicitAccess.claims.iat;
    check(
      'implicit access token claims use the app issuer, client audience, subject and configured lifetime',
      implicitAccess.header.kid === FIXTURE.certId &&
        implicitAccess.claims.iss === appIssuer &&
        implicitAccess.claims.aud === FIXTURE.clientId &&
        implicitAccess.claims.sub === credentials.username &&
        implicitAccess.claims.exp - implicitAccess.claims.iat === FIXTURE.accessTokenTtlSeconds &&
        sortedScopeList(implicitAccess.claims.scope).join(' ') === sortedScopes('openid profile email').join(' '),
      'scope=' + JSON.stringify(implicitAccess.claims.scope),
    );
  }

  // 9. Implicit response_type=id_token (fragment redirect)
  const implicitIdState = options.state + '-implicit-id';
  const implicitIdNonce = options.nonce + '-implicit-id';
  const implicitIdQuery = new URLSearchParams({
    response_type: 'id_token',
    client_id: FIXTURE.clientId,
    redirect_uri: FIXTURE.redirectUri,
    scope: 'openid profile email',
    state: implicitIdState,
    nonce: implicitIdNonce,
  });
  const implicitId = await request(
    baseUrl,
    userJar,
    'GET',
    AUTHORIZE_BASE + '/oauth2/auth?' + implicitIdQuery.toString(),
    { headers: { accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8' } },
  );
  record('appImplicitIdToken', {
    ...common(implicitId),
    location: normalizeImplicitFragment(implicitId.location, baseUrl, implicitIdNonce),
  });
  const implicitIdFragment = parseFragmentLocation(implicitId.location, baseUrl)?.fragment || {};
  check(
    'implicit response_type=id_token redirects to the fragment with a valid ID token, nonce and state',
    implicitId.httpStatus === 302 &&
      typeof implicitIdFragment.id_token === 'string' &&
      implicitIdFragment.state === implicitIdState &&
      verifyJwtSignature(implicitIdFragment.id_token, jwk),
    'status=' + implicitId.httpStatus,
  );
  if (typeof implicitIdFragment.id_token === 'string') {
    const implicitIdToken = decodeJwt(implicitIdFragment.id_token);
    observations.implicitIdTokenLifetime = implicitIdToken.claims.exp - implicitIdToken.claims.iat;
    check(
      'implicit ID token has the nonce, session claims and configured lifetime',
      implicitIdToken.header.kid === FIXTURE.certId &&
        implicitIdToken.claims.iss === appIssuer &&
        implicitIdToken.claims.aud === FIXTURE.clientId &&
        implicitIdToken.claims.nonce === implicitIdNonce &&
        implicitIdToken.claims.exp - implicitIdToken.claims.iat === FIXTURE.idTokenTtlSeconds &&
        typeof implicitIdToken.claims.auth_time === 'number' &&
        typeof implicitIdToken.claims.sid === 'string',
      'lifetime=' + (implicitIdToken.claims.exp - implicitIdToken.claims.iat),
    );
  }

  // 10. RFC 8628 device authorization flow
  const deviceAuthorization = await request(
    baseUrl,
    clientJar,
    'POST',
    AUTHORIZE_BASE + '/oauth2/device_authorization',
    {
      headers: { authorization: authHeader, accept: 'application/json' },
      body: new URLSearchParams({ scope: 'profile email' }).toString(),
    },
  );
  const deviceBody = deviceAuthorization.body || {};
  const userCode = typeof deviceBody.user_code === 'string' ? deviceBody.user_code : null;
  const deviceCode = typeof deviceBody.device_code === 'string' ? deviceBody.device_code : null;
  const normalizedDeviceBody = deviceBody
    ? {
        ...deviceBody,
        device_code: typeof deviceBody.device_code === 'string' ? '<device_code>' : deviceBody.device_code,
        user_code: typeof deviceBody.user_code === 'string' ? '<user_code>' : deviceBody.user_code,
        verification_uri: replaceBase(deviceBody.verification_uri, baseUrl),
        verification_uri_complete:
          typeof deviceBody.verification_uri_complete === 'string'
            ? replaceBase(deviceBody.verification_uri_complete, baseUrl).split(userCode || '').join('<user_code>')
            : deviceBody.verification_uri_complete,
      }
    : null;
  recordDevice('appDeviceAuthorization', {
    ...common(deviceAuthorization),
    body: normalizedDeviceBody,
  });
  checkDevice(
    'device_authorization returns a device code, user code, verification URI and device-code lifetime',
    deviceAuthorization.httpStatus === 200 &&
      typeof deviceBody.device_code === 'string' &&
      typeof deviceBody.user_code === 'string' &&
      /^[A-Z0-9]{4}-[A-Z0-9]{4}$/.test(deviceBody.user_code) &&
      deviceBody.verification_uri === baseUrl + AUTHORIZE_BASE + '/oauth2/device_verification' &&
      typeof deviceBody.verification_uri_complete === 'string' &&
      deviceBody.verification_uri_complete.includes(deviceBody.user_code) &&
      deviceBody.expires_in === FIXTURE.deviceCodeTtlSeconds,
    'status=' + deviceAuthorization.httpStatus + ' error=' + (deviceBody.error || ''),
  );
  if (!deviceCode || !userCode) {
    return finish();
  }
  const pending = await request(baseUrl, clientJar, 'POST', AUTHORIZE_BASE + '/oauth2/token', {
    headers: { authorization: authHeader, accept: 'application/json' },
    body: new URLSearchParams({ grant_type: DEVICE_GRANT, device_code: deviceCode }).toString(),
  });
  recordDevice('appDevicePending', {
    ...common(pending),
    error: pending.body?.error || null,
  });
  checkDevice(
    'polling the device code before consent answers 400 authorization_pending',
    pending.httpStatus === 400 && pending.body?.error === 'authorization_pending',
    'status=' + pending.httpStatus + ' error=' + (pending.body?.error || ''),
  );

  const consentPage = await request(
    baseUrl,
    userJar,
    'GET',
    AUTHORIZE_BASE + '/oauth2/device_verification?user_code=' + encodeURIComponent(userCode),
    { headers: { accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8' } },
  );
  const consent = parseConsentPage(consentPage.text, baseUrl);
  recordDevice('appDeviceConsentPage', {
    ...common(consentPage),
    isHtml: /text\/html/i.test(consentPage.contentType || ''),
    actionPath: consent.actionPath,
    hiddenNames: consent.hiddenNames,
    scopes: consent.scopes,
    hasConsentForm: consent.hasConsentForm,
    showsUserCode: consentPage.text.includes(userCode),
  });
  checkDevice(
    'device_verification shows a consent form naming the client, user code and requested scopes',
    consentPage.httpStatus === 200 &&
      /text\/html/i.test(consentPage.contentType || '') &&
      consent.actionPath === AUTHORIZE_BASE + '/oauth2/device_verification' &&
      consent.hiddenNames.join(',') === 'client_id,state,user_code' &&
      consent.clientId === FIXTURE.clientId &&
      consent.userCode === userCode &&
      typeof consent.state === 'string' &&
      consent.state.length > 0 &&
      consent.scopes.includes('profile') &&
      consent.scopes.includes('email') &&
      consentPage.text.includes(userCode),
    'status=' + consentPage.httpStatus + ' scopes=' + consent.scopes.join(','),
  );
  if (consentPage.httpStatus !== 200 || typeof consent.state !== 'string') {
    return finish();
  }
  const consentForm = new URLSearchParams();
  consentForm.append('client_id', consent.clientId || FIXTURE.clientId);
  consentForm.append('state', consent.state);
  consentForm.append('user_code', consent.userCode || userCode);
  for (const scope of FIXTURE.consentScopes) {
    consentForm.append('scope', scope);
  }
  const consentPost = await request(
    baseUrl,
    userJar,
    'POST',
    consent.actionPath || AUTHORIZE_BASE + '/oauth2/device_verification',
    {
      headers: {
        'content-type': 'application/x-www-form-urlencoded',
        accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
      },
      body: consentForm.toString(),
    },
  );
  recordDevice('appDeviceConsentPost', {
    ...common(consentPost),
    location: normalizeLocation(consentPost.location, baseUrl),
  });
  const consentLocation = normalizeLocation(consentPost.location, baseUrl);
  checkDevice(
    'posting device consent redirects to the success marker',
    consentPost.httpStatus === 302 &&
      consentLocation !== null &&
      consentLocation.pathname === '/' &&
      consentLocation.params.some(([key, value]) => key === 'success' && value === ''),
    'status=' + consentPost.httpStatus,
  );

  const deviceToken = await request(baseUrl, clientJar, 'POST', AUTHORIZE_BASE + '/oauth2/token', {
    headers: { authorization: authHeader, accept: 'application/json' },
    body: new URLSearchParams({ grant_type: DEVICE_GRANT, device_code: deviceCode }).toString(),
  });
  const deviceTokens = deviceToken.body || {};
  recordDevice('appDeviceToken', {
    ...common(deviceToken),
    body:
      typeof deviceTokens.access_token === 'string'
        ? normalizeTokenResponse(deviceTokens, baseUrl, '')
        : normalizeBody(deviceToken.body),
  });
  checkDevice(
    'polling the consented device code returns an access token, refresh token and consented scopes',
    deviceToken.httpStatus === 200 &&
      typeof deviceTokens.access_token === 'string' &&
      typeof deviceTokens.refresh_token === 'string' &&
      deviceTokens.token_type === 'Bearer' &&
      deviceTokens.id_token === undefined &&
      sortedScopes(deviceTokens.scope).join(' ') === sortedScopes('profile email').join(' '),
    'status=' + deviceToken.httpStatus + ' error=' + (deviceTokens.error || ''),
  );
  if (deviceToken.httpStatus === 200 && typeof deviceTokens.access_token === 'string') {
    const deviceAccess = decodeJwt(deviceTokens.access_token);
    observations.deviceAccessTokenLifetime = deviceAccess.claims.exp - deviceAccess.claims.iat;
    checkDevice(
      'device-flow access token carries the app issuer, client audience, subject and configured lifetime',
      deviceAccess.header.kid === FIXTURE.certId &&
        deviceAccess.claims.iss === appIssuer &&
        deviceAccess.claims.aud === FIXTURE.clientId &&
        deviceAccess.claims.sub === credentials.username &&
        deviceAccess.claims.exp - deviceAccess.claims.iat === FIXTURE.accessTokenTtlSeconds &&
        sortedScopeList(deviceAccess.claims.scope).join(' ') === sortedScopes('profile email').join(' ') &&
        verifyJwtSignature(deviceTokens.access_token, jwk),
      'lifetime=' + (deviceAccess.claims.exp - deviceAccess.claims.iat),
    );
  }

  return finish();
}

// --- minimal Redis RESP client (guard counters, consent cleanup, session app-access patch) ---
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
      snapshot.set(key, {
        value: await client.command('GET', key),
        pttl: await client.command('PTTL', key),
      });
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

async function clearFixtureConsent(client) {
  for (const key of await scanKeys(client, CONSENT_PATTERN)) {
    await client.command('DEL', key);
  }
}

async function grantFixtureAppToSession(client, sessionId) {
  const key = 'brainid:auth:session:sessions:' + sessionId;
  const type = await client.command('TYPE', key);
  if (type === 'hash') {
    const raw = await client.command('HGET', key, 'sessionAttr:SPRING_SECURITY_CONTEXT');
    if (typeof raw !== 'string' || raw.length === 0) {
      return 'no-spring-context';
    }
    let context;
    try {
      context = JSON.parse(raw);
    } catch {
      return 'unparseable-spring-context';
    }
    const principal = context && context.authentication && context.authentication.principal;
    if (!principal || typeof principal !== 'object') {
      return 'no-principal';
    }
    principal.applications = [
      'java.util.ArrayList',
      [
        {
          '@class': 'cn.tolim.brainid.support.security.userdetails.Application',
          id: FIXTURE.appId,
          code: FIXTURE.appCode,
          name: FIXTURE.appName,
          groups: ['java.util.ArrayList', []],
        },
      ],
    ];
    await client.command('HSET', key, 'sessionAttr:SPRING_SECURITY_CONTEXT', JSON.stringify(context));
    return 'patched';
  }
  if (type === 'string') {
    try {
      const doc = JSON.parse(await client.command('GET', key));
      const authentication = doc && doc.attributes && doc.attributes['brainid.auth.authentication'];
      if (authentication && typeof authentication === 'object') {
        authentication.applications = [FIXTURE.appCode];
        await client.command('SET', key, JSON.stringify(doc), 'KEEPTTL');
        return 'patched';
      }
      if (doc && doc.attributes) {
        return 'auth-session-without-application-list';
      }
    } catch {
      // fall through
    }
    return 'string-session';
  }
  return 'missing';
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
  const args = process.argv.slice(2);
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
  const options = {
    state: 'state-' + crypto.randomBytes(8).toString('hex'),
    nonce: 'nonce-' + crypto.randomBytes(8).toString('hex'),
  };
  const bases = args.map((argument) => argument.replace(/\/+$/, ''));
  for (const base of bases) {
    const parsed = new URL(base);
    if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
      throw new Error('base URL must be http(s): ' + base);
    }
  }

  const host = process.env.BRAINID_E2E_REDIS_HOST || process.env.SPRING_DATA_REDIS_HOST || 'localhost';
  const port = process.env.BRAINID_E2E_REDIS_PORT || process.env.SPRING_DATA_REDIS_PORT || '6379';
  const db = process.env.BRAINID_E2E_REDIS_DB || process.env.SPRING_DATA_REDIS_DATABASE || '9';
  const password = process.env.BRAINID_E2E_REDIS_PASSWORD || '';
  let redis;
  try {
    redis = await RespConnection.open({ host, port, db, password });
  } catch (error) {
    console.error(
      'e2e-oidc-app: Redis is required for the app-scoped session fixture and device consent cleanup (' +
        host +
        ':' +
        port +
        '/' +
        db +
        '): ' +
        error.message,
    );
    process.exit(2);
  }
  let snapshot;
  let outcomes = [];
  try {
    snapshot = await snapshotCounters(redis);
    if (snapshot.size > 0) {
      await redis.command('DEL', ...snapshot.keys());
    }
    for (const base of bases) {
      await clearFixtureConsent(redis);
      outcomes.push(await runFlow(base, credentials, options, redis, bases.length > 1));
    }
  } finally {
    try {
      await restoreCounters(redis, snapshot || new Map());
    } catch (error) {
      console.error('e2e-oidc-app: restoring Redis counters failed: ' + error.message);
    }
    redis.close();
  }

  if (outcomes.length === 1) {
    const outcome = outcomes[0];
    console.log(JSON.stringify(outcome, null, 2));
    process.exitCode = outcome.passed ? 0 : 1;
    return;
  }

  const [java, rust] = outcomes;
  const diffs = [];
  for (const step of new Set([...Object.keys(java.steps), ...Object.keys(rust.steps)])) {
    if (!sameJson(java.steps[step], rust.steps[step])) {
      diffs.push({ step, java: java.steps[step] ?? null, rust: rust.steps[step] ?? null });
    }
  }
  const match = diffs.length === 0 && java.passed && rust.passed;
  const deviceDiffs = [];
  for (const step of new Set([...Object.keys(java.deviceSteps), ...Object.keys(rust.deviceSteps)])) {
    if (!sameJson(java.deviceSteps[step], rust.deviceSteps[step])) {
      deviceDiffs.push({
        step,
        java: java.deviceSteps[step] ?? null,
        rust: rust.deviceSteps[step] ?? null,
      });
    }
  }
  const deviceMatch = deviceDiffs.length === 0 && java.devicePassed && rust.devicePassed;
  const summary = {
    match,
    javaBaseUrl: java.baseUrl,
    rustBaseUrl: rust.baseUrl,
    comparedSteps: Object.keys(java.steps).filter((step) => step in rust.steps),
    observations: { java: java.observations, rust: rust.observations },
    checks: {
      java: { total: java.checks.total, passed: java.checks.passed, failures: java.checks.failures },
      rust: { total: rust.checks.total, passed: rust.checks.passed, failures: rust.checks.failures },
    },
    diffs,
    deviceFlow: {
      match: deviceMatch,
      comparedSteps: Object.keys(java.deviceSteps).filter((step) => step in rust.deviceSteps),
      checks: {
        java: {
          total: java.deviceChecks.total,
          passed: java.deviceChecks.passed,
          failures: java.deviceChecks.failures,
        },
        rust: {
          total: rust.deviceChecks.total,
          passed: rust.deviceChecks.passed,
          failures: rust.deviceChecks.failures,
        },
      },
      diffs: deviceDiffs,
      note:
        'Java\'s custom RedisOAuth2AuthorizationService does not index device_code/user_code tokens and its app-scoped device_authorization returns the raw {appCode} verification_uri template, so the Java device flow always stops with invalid_grant. The Rust RFC 8628 flow completes (single-server run). This block is reported separately and is not part of match.',
    },
  };
  console.log(JSON.stringify(summary, null, 2));
  process.exitCode = match ? 0 : 1;
}

main().catch((error) => {
  console.error('e2e-oidc-app: ' + (error && error.stack ? error.stack : error));
  process.exit(1);
});
