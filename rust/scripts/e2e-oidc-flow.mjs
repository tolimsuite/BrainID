#!/usr/bin/env node
// End-to-end verification of the internal OIDC authorization-code flow (client uc) against a
// running brainid-auth server.
//
// Usage:
//   node rust/scripts/e2e-oidc-flow.mjs <base-url>
//   node rust/scripts/e2e-oidc-flow.mjs <java-base-url> <rust-base-url>
//
// With two base URLs the script runs the same browser-like flow (PKCE S256, state, nonce,
// password login, code exchange, refresh, USERINFO, introspection, revocation) against each
// server and compares the normalized outcomes. It never prints secrets, cookies or tokens.
//
// The UC client is configured with client id "uc" and redirect_uri
// BRAINID_SERVER_UCPUBLICBASEURL + "/login/oauth2/code/uc".
// Environment:
//   BRAINID_E2E_OIDC_CLIENT_SECRET     required; the internal uc client secret configured on both
//                                      servers (also accepts BRAINID_AUTH_UC_CLIENT_SECRET or
//                                      BRAINID_AUTH_CLIENTS_UC_SECRET)
//   BRAINID_E2E_OIDC_REDIRECT_URI      optional; default http://localhost:1989/login/oauth2/code/uc
//   BRAINID_E2E_ADMIN_USERNAME         password-login username (default parsonbyte)
//   BRAINID_E2E_ADMIN_PASSWORD         password-login password (default local stack value)
//   BRAINID_E2E_REDIS_GUARD=off        skip the login-failure / rate-limit counter guard
//   BRAINID_E2E_REDIS_HOST / PORT / DB / PASSWORD   local Redis used by the guard
//                                                    (defaults localhost / 6379 / 9)

import crypto from 'node:crypto';
import net from 'node:net';

const API = '/apis/brainid.tolim.cn/v1';
const CSRF_COOKIE = '__Host-Csrf-Cookie-9gw1t3s3';
const SESSION_COOKIE = '__Secure-Session-Cookie-44wiygwj';
const LAST_LOGIN_COOKIE = 'Last-Login-Identity-f2zsb3nr';

const CLIENT_ID = 'uc';
const DEFAULT_REDIRECT_URI = 'http://localhost:1989/login/oauth2/code/uc';
const REQUESTED_SCOPE = 'openid profile email phone';

const DEFAULT_USERNAME = 'parsonbyte';
const DEFAULT_PASSWORD = 'Brainid@2026';
const GUARD_PATTERNS = ['brainid:auth:login_failure:*', 'brainid:rate_limit:login:*'];

function usage() {
  return [
    'Usage: node rust/scripts/e2e-oidc-flow.mjs <base-url>',
    '       node rust/scripts/e2e-oidc-flow.mjs <java-base-url> <rust-base-url>',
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
  return String(value || '')
    .split(/\s+/)
    .filter(Boolean)
    .sort();
}

function sortedParams(url) {
  return [...url.searchParams.entries()]
    .filter(([key]) => key !== 'error_description' && key !== 'error_uri')
    .map(([key, value]) => [key, value])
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
    params = params.map(([key, value]) =>
      key === 'code' ? [key, '<authorization_code>'] : [key, value],
    );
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
  };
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
  const normalizedHeader = {
    alg: header.alg,
    kidKind: typeof header.kid === 'string' && header.kid.length > 0 ? 'string' : typeof header.kid,
  };
  return { kind, header: normalizedHeader, claims: normalized };
}

function normalizeTokenResponse(body, baseUrl, nonce, kind) {
  const access = normalizeJwt(body.access_token, baseUrl, nonce, 'access');
  const id = normalizeJwt(body.id_token, baseUrl, nonce, 'id');
  const normalized = {
    keys: Object.keys(body).sort(),
    token_type: body.token_type,
    scope: sortedScopes(body.scope),
    expires_in_minutes: Math.round(body.expires_in / 60),
    access_token: access,
    id_token: id,
    refresh_token: {
      present: typeof body.refresh_token === 'string' && body.refresh_token.length > 0,
      opaque: typeof body.refresh_token === 'string' && !body.refresh_token.includes('.'),
    },
  };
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

async function runFlow(baseUrl, credentials, clientSecret, options) {
  const steps = {};
  const checks = [];
  const observations = {};
  const check = (name, ok, detail) => {
    checks.push(ok ? { name, ok: true } : { name, ok: false, detail });
  };
  const record = (name, step) => {
    steps[name] = step;
    if (process.env.BRAINID_E2E_OIDC_DEBUG) {
      const locationPath = step.location && typeof step.location === 'object' ? step.location.pathname : '';
      console.error('e2e-oidc-flow:', baseUrl, name, 'status=' + step.httpStatus, locationPath || '');
    }
  };
  const authHeader = 'Basic ' + Buffer.from(CLIENT_ID + ':' + clientSecret).toString('base64');
  const redirectUri = options.redirectUri;
  const state = options.state;
  const nonce = options.nonce;
  const verifier = options.verifier;
  const challenge = options.challenge;

  const jar = new CookieJar();
  const commonStep = (response) => ({
    httpStatus: response.httpStatus,
    cookieChanges: response.cookieChanges,
  });

  // 1. Discovery
  const discovery = await request(baseUrl, jar, 'GET', '/.well-known/openid-configuration');
  record('discovery', {
    ...commonStep(discovery),
    body: replaceBase(discovery.body, baseUrl),
  });
  check(
    'discovery answers 200 with the server issuer',
    discovery.httpStatus === 200 && discovery.body?.issuer === baseUrl,
    'status=' + discovery.httpStatus,
  );
  check(
    'discovery advertises the internal OIDC endpoints',
    discovery.body?.authorization_endpoint === baseUrl + '/oauth2/authorize' &&
      discovery.body?.token_endpoint === baseUrl + '/oauth2/token' &&
      discovery.body?.userinfo_endpoint === baseUrl + '/userinfo' &&
      discovery.body?.introspection_endpoint === baseUrl + '/oauth2/introspect' &&
      discovery.body?.revocation_endpoint === baseUrl + '/oauth2/revoke',
  );

  // 2. Unauthenticated authorization request (browser Accept => 302 to the login page)
  const authorizeQuery = new URLSearchParams({
    response_type: 'code',
    client_id: CLIENT_ID,
    redirect_uri: redirectUri,
    scope: REQUESTED_SCOPE,
    state,
    nonce,
    code_challenge: challenge,
    code_challenge_method: 'S256',
  });
  const authorizePending = await request(
    baseUrl,
    jar,
    'GET',
    '/oauth2/authorize?' + authorizeQuery.toString(),
    { headers: { accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8' } },
  );
  record('authorizePending', {
    ...commonStep(authorizePending),
    location: normalizeLocation(authorizePending.location, baseUrl),
  });
  check(
    'unauthenticated authorization redirects to the login page and saves the request',
    authorizePending.httpStatus === 302 &&
      normalizeLocation(authorizePending.location, baseUrl)?.pathname === '/login' &&
      authorizePending.cookieChanges.includes(SESSION_COOKIE + ':set'),
    'status=' + authorizePending.httpStatus + ' location=' + authorizePending.location,
  );
  const sessionAfterAuthorize = jar.get(SESSION_COOKIE);

  // 3. Login secret (must merge into the existing session instead of replacing it)
  const publicSecret = await request(baseUrl, jar, 'GET', API + '/public_secret?type=login');
  const loginSecret = publicSecret.body?.result?.secret;
  check(
    'public_secret answers 200 with a 32-byte secret and keeps the existing session cookie',
    publicSecret.httpStatus === 200 &&
      typeof loginSecret === 'string' &&
      Buffer.from(loginSecret, 'base64').length === 32 &&
      jar.get(SESSION_COOKIE) === sessionAfterAuthorize &&
      !publicSecret.cookieChanges.includes(SESSION_COOKIE + ':set'),
    'status=' + publicSecret.httpStatus + ' cookieChanges=' + publicSecret.cookieChanges.join(','),
  );
  record('publicSecret', {
    ...commonStep(publicSecret),
    body: normalizeBody(publicSecret.body),
  });
  if (typeof loginSecret !== 'string') {
    return finish();
  }

  // 4. Password login through the real encrypted form contract, then resume the saved request
  const form = new URLSearchParams({
    username: credentials.username,
    password: encryptPassword(credentials.password, loginSecret),
    'remember-me': 'false',
  });
  const login = await request(baseUrl, jar, 'POST', API + '/login', {
    headers: { 'content-type': 'application/x-www-form-urlencoded' },
    body: form.toString(),
  });
  record('login', {
    ...commonStep(login),
    body: normalizeBody(login.body),
  });
  check(
    'password login answers 200 and rotates the session and CSRF cookies',
    login.httpStatus === 200 &&
      login.body?.status === '200' &&
      login.body?.success === true &&
      login.cookieChanges.includes(SESSION_COOKIE + ':set') &&
      login.cookieChanges.includes(CSRF_COOKIE + ':cleared') &&
      login.cookieChanges.includes(CSRF_COOKIE + ':set'),
    'status=' + login.httpStatus,
  );
  if (login.httpStatus !== 200 || login.body?.success !== true) {
    observations.loginOutcome = 'rejected';
    return finish();
  }
  const loginContinue = await request(baseUrl, jar, 'GET', API + '/login/continue');
  record('loginContinue', {
    ...commonStep(loginContinue),
    location: normalizeLocation(loginContinue.location, baseUrl),
  });
  const savedLocation = normalizeLocation(loginContinue.location, baseUrl);
  check(
    'login/continue redirects back to the saved authorization request',
    loginContinue.httpStatus === 302 &&
      savedLocation?.pathname === '/oauth2/authorize' &&
      savedLocation.params.some(([key, value]) => key === 'state' && value === state) &&
      savedLocation.params.some(([key]) => key === 'continue'),
    'status=' + loginContinue.httpStatus + ' location=' + loginContinue.location,
  );

  // 5. Authenticated authorization request => authorization code redirect (uc needs no consent)
  const authorizeGrant = await request(baseUrl, jar, 'GET', loginContinue.location, {
    headers: { accept: 'text/html' },
  });
  record('authorize', {
    ...commonStep(authorizeGrant),
    location: normalizeLocation(authorizeGrant.location, baseUrl, { codePlaceholder: true }),
  });
  let code = null;
  try {
    code = new URL(authorizeGrant.location, baseUrl).searchParams.get('code');
  } catch {
    code = null;
  }
  const authorizedUrl =
    authorizeGrant.location === null ? null : new URL(authorizeGrant.location, baseUrl);
  check(
    'authenticated authorization redirects to the client callback with a code and the original state',
    authorizeGrant.httpStatus === 302 &&
      authorizedUrl !== null &&
      authorizedUrl.origin === new URL(redirectUri).origin &&
      authorizedUrl.pathname === new URL(redirectUri).pathname &&
      authorizedUrl.searchParams.get('state') === state &&
      typeof code === 'string' &&
      code.length > 0,
    'status=' + authorizeGrant.httpStatus + ' location=' + authorizeGrant.location,
  );
  observations.consentRequired = false;
  if (typeof code !== 'string') {
    return finish();
  }

  // 5b. Missing PKCE is rejected (only error code and state are compared; description is localized)
  const noPkceQuery = new URLSearchParams({
    response_type: 'code',
    client_id: CLIENT_ID,
    redirect_uri: redirectUri,
    scope: REQUESTED_SCOPE,
    state: options.state + '-no-pkce',
    nonce,
  });
  const missingPkce = await request(baseUrl, jar, 'GET', '/oauth2/authorize?' + noPkceQuery.toString(), {
    headers: { accept: 'text/html' },
  });
  const missingPkceLocation = normalizeLocation(missingPkce.location, baseUrl);
  const missingPkceParams = Object.fromEntries((missingPkceLocation?.params || []).filter(([key]) => ['error', 'state'].includes(key)));
  record('authorizeMissingPkce', {
    ...commonStep(missingPkce),
    location: {
      origin: missingPkceLocation?.origin,
      pathname: missingPkceLocation?.pathname,
      params: Object.keys(missingPkceParams).sort().map((key) => [key, missingPkceParams[key]]),
    },
  });
  check(
    'authorization without a PKCE challenge is rejected with invalid_request and the state',
    missingPkce.httpStatus === 302 &&
      missingPkceParams.error === 'invalid_request' &&
      missingPkceParams.state === options.state + '-no-pkce',
    'status=' + missingPkce.httpStatus + ' location=' + missingPkce.location,
  );

  // 6. Authorization code exchange with Basic client auth and PKCE verifier
  const tokenForm = new URLSearchParams({
    grant_type: 'authorization_code',
    code,
    redirect_uri: redirectUri,
    code_verifier: verifier,
  });
  const token = await request(baseUrl, jar, 'POST', '/oauth2/token', {
    headers: { authorization: authHeader, accept: 'application/json' },
    body: tokenForm.toString(),
  });
  const tokens = token.body || {};
  record('token', {
    ...commonStep(token),
    body: tokens.access_token && tokens.id_token ? normalizeTokenResponse(tokens, baseUrl, nonce, 'authorization_code') : normalizeBody(tokens),
  });
  check(
    'token exchange answers 200 with access_token, id_token, refresh_token, token_type and scope',
    token.httpStatus === 200 &&
      typeof tokens.access_token === 'string' &&
      typeof tokens.id_token === 'string' &&
      typeof tokens.refresh_token === 'string' &&
      tokens.token_type === 'Bearer' &&
      sortedScopes(tokens.scope).join(' ') === sortedScopes(REQUESTED_SCOPE).join(' '),
    'status=' + token.httpStatus + ' error=' + (tokens.error || ''),
  );
  if (token.httpStatus !== 200 || typeof tokens.access_token !== 'string') {
    return finish();
  }

  const access = decodeJwt(tokens.access_token);
  const idToken = decodeJwt(tokens.id_token);
  observations.accessTokenLifetime = access.claims.exp - access.claims.iat;
  observations.idTokenLifetime = idToken.claims.exp - idToken.claims.iat;
  observations.accessTokenAudienceShape = Array.isArray(access.claims.aud) ? 'array' : typeof access.claims.aud;
  observations.idTokenAudienceShape = Array.isArray(idToken.claims.aud) ? 'array' : typeof idToken.claims.aud;
  check(
    'access token claims use the Java scalar audience and requested scopes',
    access.header.alg === 'RS256' &&
      access.claims.iss === baseUrl &&
      access.claims.sub === credentials.username &&
      access.claims.aud === CLIENT_ID &&
      access.claims.exp - access.claims.iat === 600 &&
      access.claims.nbf === access.claims.iat &&
      Array.isArray(access.claims.scope) &&
      [...access.claims.scope].sort().join(' ') === sortedScopes(REQUESTED_SCOPE).join(' ') &&
      typeof access.claims.jti === 'string',
    'aud=' + JSON.stringify(access.claims.aud) + ' scope=' + JSON.stringify(access.claims.scope),
  );
  check(
    'ID token claims include the original nonce, scalar audience, azp and auth_time',
    idToken.header.alg === 'RS256' &&
      idToken.claims.iss === baseUrl &&
      typeof idToken.claims.sub === 'string' &&
      idToken.claims.sub.length > 0 &&
      idToken.claims.aud === CLIENT_ID &&
      idToken.claims.azp === CLIENT_ID &&
      idToken.claims.nonce === nonce &&
      idToken.claims.exp - idToken.claims.iat === 1800 &&
      typeof idToken.claims.auth_time === 'number' &&
      idToken.claims.auth_time <= idToken.claims.iat &&
      idToken.claims.iat - idToken.claims.auth_time <= 300 &&
      typeof idToken.claims.sid === 'string',
    'nonceMatches=' + (idToken.claims.nonce === nonce) + ' aud=' + JSON.stringify(idToken.claims.aud),
  );

  // 7. USERINFO
  const userinfo = await request(baseUrl, jar, 'GET', '/userinfo', {
    headers: { authorization: 'Bearer ' + tokens.access_token },
  });
  const userinfoBody = userinfo.body ? { ...userinfo.body } : userinfo.body;
  if (userinfoBody && typeof userinfoBody.updated_at === 'string') {
    observations.userinfoUpdatedAtFormat = /^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}$/.test(userinfoBody.updated_at);
    userinfoBody.updated_at = '<timestamp>';
  }
  record('userinfo', {
    ...commonStep(userinfo),
    body: userinfoBody,
  });
  check(
    'userinfo answers 200 with the scoped profile claims, including picture:null',
    userinfo.httpStatus === 200 &&
      userinfo.body?.sub === idToken.claims.sub &&
      userinfo.body?.preferred_username === credentials.username &&
      userinfo.body?.email === (idToken.claims.email ?? userinfo.body?.email) &&
      typeof userinfo.body?.email_verified === 'boolean' &&
      typeof userinfo.body?.phone_number_verified === 'boolean' &&
      Object.prototype.hasOwnProperty.call(userinfo.body || {}, 'picture') &&
      userinfo.body?.picture === null,
    'status=' + userinfo.httpStatus,
  );

  // 8. Introspection (access + refresh)
  const introspectAccess = await request(baseUrl, jar, 'POST', '/oauth2/introspect', {
    headers: { authorization: authHeader },
    body: new URLSearchParams({ token: tokens.access_token }).toString(),
  });
  record('introspectAccess', {
    ...commonStep(introspectAccess),
    body: introspectAccess.body ? normalizeIntrospection(introspectAccess.body, baseUrl) : null,
  });
  check(
    'access-token introspection is active with subject, audience, scope and token timestamps',
    introspectAccess.httpStatus === 200 &&
      introspectAccess.body?.active === true &&
      introspectAccess.body?.sub === access.claims.sub &&
      JSON.stringify(introspectAccess.body?.aud) === JSON.stringify([CLIENT_ID]) &&
      sortedScopes(introspectAccess.body?.scope).join(' ') === sortedScopes(REQUESTED_SCOPE).join(' ') &&
      introspectAccess.body?.client_id === CLIENT_ID &&
      introspectAccess.body?.token_type === 'Bearer' &&
      introspectAccess.body?.jti === access.claims.jti &&
      introspectAccess.body?.exp === access.claims.exp &&
      introspectAccess.body?.iat === access.claims.iat,
    'status=' + introspectAccess.httpStatus + ' active=' + introspectAccess.body?.active,
  );
  const introspectRefresh = await request(baseUrl, jar, 'POST', '/oauth2/introspect', {
    headers: { authorization: authHeader },
    body: new URLSearchParams({ token: tokens.refresh_token }).toString(),
  });
  record('introspectRefresh', {
    ...commonStep(introspectRefresh),
    body: introspectRefresh.body ? normalizeIntrospection(introspectRefresh.body, baseUrl) : null,
  });
  check(
    'refresh-token introspection is active and has the 8 hour lifetime',
    introspectRefresh.httpStatus === 200 &&
      introspectRefresh.body?.active === true &&
      introspectRefresh.body?.client_id === CLIENT_ID &&
      typeof introspectRefresh.body?.exp === 'number' &&
      typeof introspectRefresh.body?.iat === 'number' &&
      introspectRefresh.body.exp - introspectRefresh.body.iat === 8 * 3600,
    'status=' + introspectRefresh.httpStatus + ' lifetime=' + (introspectRefresh.body?.exp - introspectRefresh.body?.iat),
  );

  // 9. Refresh-token grant + rotation
  const refreshed = await request(baseUrl, jar, 'POST', '/oauth2/token', {
    headers: { authorization: authHeader },
    body: new URLSearchParams({
      grant_type: 'refresh_token',
      refresh_token: tokens.refresh_token,
    }).toString(),
  });
  const refreshedTokens = refreshed.body || {};
  record('refresh', {
    ...commonStep(refreshed),
    body:
      refreshedTokens.access_token && refreshedTokens.id_token
        ? normalizeTokenResponse(refreshedTokens, baseUrl, nonce, 'refresh_token')
        : normalizeBody(refreshedTokens),
  });
  check(
    'refresh_token grant rotates the refresh token and issues new access and ID tokens',
    refreshed.httpStatus === 200 &&
      typeof refreshedTokens.access_token === 'string' &&
      typeof refreshedTokens.id_token === 'string' &&
      typeof refreshedTokens.refresh_token === 'string' &&
      refreshedTokens.refresh_token !== tokens.refresh_token &&
      refreshedTokens.token_type === 'Bearer' &&
      sortedScopes(refreshedTokens.scope).join(' ') === sortedScopes(REQUESTED_SCOPE).join(' '),
    'status=' + refreshed.httpStatus + ' error=' + (refreshedTokens.error || ''),
  );
  if (refreshed.httpStatus === 200 && typeof refreshedTokens.access_token === 'string') {
    const refreshedId = decodeJwt(refreshedTokens.id_token);
    check(
      'refreshed ID token keeps subject, sid and auth_time and drops the authorization-code nonce',
      refreshedId.claims.sub === idToken.claims.sub &&
        refreshedId.claims.sid === idToken.claims.sid &&
        refreshedId.claims.auth_time === idToken.claims.auth_time &&
        refreshedId.claims.nonce === undefined &&
        refreshedId.claims.exp - refreshedId.claims.iat === 1800,
    );
  }
  const oldRefresh = await request(baseUrl, jar, 'POST', '/oauth2/introspect', {
    headers: { authorization: authHeader },
    body: new URLSearchParams({ token: tokens.refresh_token }).toString(),
  });
  record('introspectOldRefresh', {
    ...commonStep(oldRefresh),
    body: oldRefresh.body,
  });
  const oldAccess = await request(baseUrl, jar, 'POST', '/oauth2/introspect', {
    headers: { authorization: authHeader },
    body: new URLSearchParams({ token: tokens.access_token }).toString(),
  });
  record('introspectOldAccess', {
    ...commonStep(oldAccess),
    body: oldAccess.body,
  });
  check(
    'rotating the refresh token invalidates both the old refresh token and the old access token',
    oldRefresh.body?.active === false && oldAccess.body?.active === false,
  );
  const reuseRefresh = await request(baseUrl, jar, 'POST', '/oauth2/token', {
    headers: { authorization: authHeader },
    body: new URLSearchParams({
      grant_type: 'refresh_token',
      refresh_token: tokens.refresh_token,
    }).toString(),
  });
  record('reuseOldRefresh', {
    ...commonStep(reuseRefresh),
    body: reuseRefresh.body,
  });
  check(
    'reusing a rotated refresh token answers 400 invalid_grant without extra fields',
    reuseRefresh.httpStatus === 400 &&
      reuseRefresh.body?.error === 'invalid_grant' &&
      Object.keys(reuseRefresh.body || {}).length === 1,
  );

  // 10. Revoke the refreshed access token; USERINFO and introspection see it revoked
  if (typeof refreshedTokens.access_token === 'string') {
    const revoke = await request(baseUrl, jar, 'POST', '/oauth2/revoke', {
      headers: { authorization: authHeader },
      body: new URLSearchParams({ token: refreshedTokens.access_token }).toString(),
    });
    record('revoke', {
      httpStatus: revoke.httpStatus,
      body: revoke.text === '' ? null : normalizeBody(revoke.body),
    });
    check(
      'revocation answers 200 with an empty body',
      revoke.httpStatus === 200 && revoke.text === '',
      'status=' + revoke.httpStatus,
    );
    const afterRevokeIntrospect = await request(baseUrl, jar, 'POST', '/oauth2/introspect', {
      headers: { authorization: authHeader },
      body: new URLSearchParams({ token: refreshedTokens.access_token }).toString(),
    });
    record('introspectAfterRevoke', {
      ...commonStep(afterRevokeIntrospect),
      body: afterRevokeIntrospect.body,
    });
    const afterRevokeUserinfo = await request(baseUrl, jar, 'GET', '/userinfo', {
      headers: { authorization: 'Bearer ' + refreshedTokens.access_token },
    });
    record('userinfoAfterRevoke', {
      ...commonStep(afterRevokeUserinfo),
      body: afterRevokeUserinfo.body,
    });
    check(
      'revoked access token is inactive in introspection and rejected by USERINFO as bare invalid_token',
      afterRevokeIntrospect.httpStatus === 200 &&
        afterRevokeIntrospect.body?.active === false &&
        afterRevokeUserinfo.httpStatus === 401 &&
        afterRevokeUserinfo.body?.error === 'invalid_token' &&
        Object.keys(afterRevokeUserinfo.body || {}).length === 1,
      'introspect=' + JSON.stringify(afterRevokeIntrospect.body) + ' userinfo=' + JSON.stringify(afterRevokeUserinfo.body),
    );
  }

  // 11. Authorization code is single use
  const replay = await request(baseUrl, jar, 'POST', '/oauth2/token', {
    headers: { authorization: authHeader },
    body: tokenForm.toString(),
  });
  record('replayAuthorizationCode', {
    ...commonStep(replay),
    body: replay.body,
  });
  check(
    'replaying the authorization code answers 400 invalid_grant without extra fields',
    replay.httpStatus === 400 &&
      replay.body?.error === 'invalid_grant' &&
      Object.keys(replay.body || {}).length === 1,
  );

  // 12. Wrong client secret is rejected
  const badClient = await request(baseUrl, jar, 'POST', '/oauth2/token', {
    headers: {
      authorization: 'Basic ' + Buffer.from(CLIENT_ID + ':wrong-secret').toString('base64'),
    },
    body: new URLSearchParams({
      grant_type: 'authorization_code',
      code: 'unused-code',
      redirect_uri: redirectUri,
      code_verifier: verifier,
    }).toString(),
  });
  record('badClientSecret', {
    ...commonStep(badClient),
    body: normalizeBody(badClient.body),
  });
  check(
    'a wrong client secret answers 401 invalid_client',
    badClient.httpStatus === 401 && badClient.body?.error === 'invalid_client',
    'status=' + badClient.httpStatus + ' body=' + JSON.stringify(badClient.body),
  );

  return finish();

  function finish() {
    const failures = checks.filter((entry) => !entry.ok);
    return {
      baseUrl,
      passed: failures.length === 0,
      observations,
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
      'e2e-oidc-flow: Redis guard unavailable (' +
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
    console.error('e2e-oidc-flow: Redis guard failed (' + error.message + '); continuing without it');
    return run();
  }
  try {
    return await run();
  } finally {
    try {
      await restoreCounters(client, snapshot);
    } catch (error) {
      console.error('e2e-oidc-flow: restoring Redis counters failed: ' + error.message);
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
  const clientSecret =
    process.env.BRAINID_E2E_OIDC_CLIENT_SECRET ||
    process.env.BRAINID_AUTH_UC_CLIENT_SECRET ||
    process.env.BRAINID_AUTH_CLIENTS_UC_SECRET;
  if (!clientSecret) {
    console.error(usage());
    console.error(
      'e2e-oidc-flow: set BRAINID_E2E_OIDC_CLIENT_SECRET (or BRAINID_AUTH_UC_CLIENT_SECRET) to the internal uc client secret configured on both servers',
    );
    process.exit(2);
  }
  const credentials = {
    username: process.env.BRAINID_E2E_ADMIN_USERNAME || DEFAULT_USERNAME,
    password: process.env.BRAINID_E2E_ADMIN_PASSWORD || DEFAULT_PASSWORD,
  };
  const verifier = crypto.randomBytes(48).toString('base64url');
  const options = {
    redirectUri: process.env.BRAINID_E2E_OIDC_REDIRECT_URI || DEFAULT_REDIRECT_URI,
    state: 'state-' + crypto.randomBytes(8).toString('hex'),
    nonce: 'nonce-' + crypto.randomBytes(8).toString('hex'),
    verifier,
    challenge: crypto.createHash('sha256').update(verifier).digest('base64url'),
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
      results.push(await runFlow(base, credentials, clientSecret, options));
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
  console.error('e2e-oidc-flow: ' + (error && error.stack ? error.stack : error));
  process.exit(1);
});
