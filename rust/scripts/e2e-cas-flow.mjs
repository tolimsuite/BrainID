#!/usr/bin/env node
// Scripted Java-vs-Rust end-to-end proof for the hosted UC CAS endpoints.
// It logs in through the real UC OIDC client chain, issues CAS tickets, validates them
// through the 2.0, p3, legacy v1 and proxy endpoints, checks single use and logs out.
import crypto from 'node:crypto';
import http from 'node:http';
import net from 'node:net';
import { FIXTURE } from './e2e-cas-fixture.mjs';

const API = '/apis/brainid.tolim.cn/v1';
const CAS_BASE = API + '/authorize/cas/' + FIXTURE.appCode;
const CSRF_COOKIE = '__Host-Csrf-Cookie-9gw1t3s3';
const SESSION_COOKIE = '__Secure-Session-Cookie-44wiygwj';
const ACCEPT_HTML = 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8';
const DEFAULT_USERNAME = 'parsonbyte';
const DEFAULT_PASSWORD = 'Brainid@2026';
const GUARD_PATTERNS = ['brainid:auth:login_failure:*', 'brainid:rate_limit:login:*'];
const APP_ORIGIN = new URL(FIXTURE.serviceUrl).origin;

function usage() {
  return [
    'Usage: node rust/scripts/e2e-cas-flow.mjs <auth-url> <uc-url>',
    '       node rust/scripts/e2e-cas-flow.mjs <java-auth-url> <java-uc-url> <rust-auth-url> <rust-uc-url>',
    '',
    'Seed the fixture first with node rust/scripts/e2e-cas-seed.mjs and remove it with --cleanup.',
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
  if (result && typeof result === 'object' && Object.prototype.hasOwnProperty.call(result, 'requestId')) {
    result.requestId = '<requestId>';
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
  if (key === 'ticket') {
    if (value.startsWith('ST-')) return '<service_ticket>';
    if (value.startsWith('PT-')) return '<proxy_ticket>';
    return '<ticket>';
  }
  if (key === 'pgt') return '<pgt>';
  if (key === 'service' || key === 'targetService' || key === 'pgtUrl') {
    return replaceBases(value, bases);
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

function locationHasParam(location, key, value) {
  return Boolean(location && location.params && location.params.some(([name, item]) => name === key && item === value));
}

function withQuery(path, params) {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null) {
      search.set(key, String(value));
    }
  }
  const encoded = search.toString();
  return encoded ? path + '?' + encoded : path;
}

function decodeXml(value) {
  return String(value)
    .replaceAll('&lt;', '<')
    .replaceAll('&gt;', '>')
    .replaceAll('&quot;', '"')
    .replaceAll('&#39;', "'")
    .replaceAll('&amp;', '&');
}

function parseCasResponse(text) {
  const raw = String(text);
  const failure = raw.match(/<cas:authenticationFailure code="([^"]*)">([\s\S]*?)<\/cas:authenticationFailure>/);
  if (failure) {
    return { kind: 'authenticationFailure', code: failure[1], message: decodeXml(failure[2]) };
  }
  const user = raw.match(/<cas:user>([\s\S]*?)<\/cas:user>/);
  if (user) {
    const attributes = {};
    const attrs = raw.match(/<cas:attributes>([\s\S]*?)<\/cas:attributes>/);
    if (attrs) {
      for (const match of attrs[1].matchAll(/<cas:([A-Za-z0-9]+)>([\s\S]*?)<\/cas:\1>/g)) {
        attributes[match[1]] = decodeXml(match[2]);
      }
    }
    const pgtIou = raw.match(/<cas:proxyGrantingTicket>([\s\S]*?)<\/cas:proxyGrantingTicket>/);
    const proxies = [...raw.matchAll(/<cas:proxy>([\s\S]*?)<\/cas:proxy>/g)].map((match) => decodeXml(match[1]));
    return {
      kind: 'authenticationSuccess',
      user: decodeXml(user[1]),
      attributes,
      proxyGrantingTicket: pgtIou ? decodeXml(pgtIou[1]) : null,
      proxies,
    };
  }
  const proxyFailure = raw.match(/<cas:proxyFailure code="([^"]*)">([\s\S]*?)<\/cas:proxyFailure>/);
  if (proxyFailure) {
    return { kind: 'proxyFailure', code: proxyFailure[1], message: decodeXml(proxyFailure[2]) };
  }
  const proxyTicket = raw.match(/<cas:proxyTicket>([\s\S]*?)<\/cas:proxyTicket>/);
  if (proxyTicket) {
    return { kind: 'proxySuccess', proxyTicket: decodeXml(proxyTicket[1]) };
  }
  return { kind: 'unknown', body: raw };
}

function normalizeCasResponse(parsed, bases) {
  if (!parsed || typeof parsed !== 'object') {
    return parsed;
  }
  if (parsed.kind === 'authenticationSuccess') {
    return {
      kind: parsed.kind,
      user: parsed.user,
      attributes: parsed.attributes,
      proxyGrantingTicket:
        parsed.proxyGrantingTicket === null
          ? null
          : parsed.proxyGrantingTicket.startsWith('PGTIOU-')
            ? '<pgt_iou>'
            : '<ticket>',
      proxies: parsed.proxies.map((value) => replaceBases(value, bases)),
    };
  }
  if (parsed.kind === 'proxySuccess') {
    return {
      kind: parsed.kind,
      proxyTicket: parsed.proxyTicket.startsWith('PT-') ? '<proxy_ticket>' : '<ticket>',
    };
  }
  return parsed;
}

function startPgtCallbackServer(port) {
  return new Promise((resolve, reject) => {
    const state = { events: [] };
    const server = http.createServer((req, res) => {
      const url = new URL(req.url || '/', 'http://127.0.0.1');
      state.events.push({
        method: req.method,
        path: url.pathname,
        queryKeys: [...url.searchParams.keys()].sort(),
        pgtId: url.searchParams.get('pgtId') || '',
        pgtIou: url.searchParams.get('pgtIou') || '',
      });
      res.writeHead(200, { 'content-type': 'text/plain' });
      res.end('ok');
    });
    server.once('error', reject);
    server.listen(port, '127.0.0.1', () => {
      state.close = () => new Promise((done) => server.close(() => done()));
      resolve(state);
    });
  });
}

async function runFlow(pair, credentials, callbackServer) {
  const { role, authBase, ucBase } = pair;
  const bases = { auth: authBase, uc: ucBase };
  const flowBases = { auth: authBase, uc: ucBase, app: APP_ORIGIN };
  const steps = {};
  const checks = [];
  const observations = {};
  const check = (name, ok, detail) => {
    checks.push(ok ? { name, ok: true } : { name, ok: false, detail: detail || '' });
  };
  const record = (name, step) => {
    steps[name] = step;
    if (process.env.BRAINID_E2E_CAS_DEBUG) {
      console.error('e2e-cas-flow:', role || 'server', name, 'status=' + step.httpStatus);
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
  const jar = new CookieJar();
  const html = { headers: { accept: ACCEPT_HTML } };
  callbackServer.events.length = 0;

  const anon = await request(ucBase, new CookieJar(), 'GET', withQuery(CAS_BASE + '/login', { service: FIXTURE.serviceUrl }), html);
  const anonLocation = normalizeLocation(anon.location, ucBase, flowBases);
  record('casLoginAnonymousHtml', { httpStatus: anon.httpStatus, location: anonLocation });
  check('anonymous browser CAS login redirects to the UC login page', anon.httpStatus === 302 && anonLocation?.origin === '<uc>' && anonLocation?.pathname === '/login', 'status=' + anon.httpStatus + ' origin=' + anonLocation?.origin + ' path=' + anonLocation?.pathname);

  const anonJson = await request(ucBase, new CookieJar(), 'GET', withQuery(CAS_BASE + '/login', { service: FIXTURE.serviceUrl }));
  record('casLoginAnonymousJson', { httpStatus: anonJson.httpStatus, body: normalizeBody(anonJson.body) });
  check('anonymous JSON CAS login answers 401', anonJson.httpStatus === 401, 'status=' + anonJson.httpStatus);

  const start = await request(ucBase, jar, 'GET', '/oauth2/authorization/uc', html);
  const authorize = start.location ? await request(authBase, jar, 'GET', start.location, html) : null;
  const publicSecret = authorize && authorize.httpStatus === 302 ? await request(authBase, jar, 'GET', API + '/public_secret?type=login') : null;
  const loginSecret = publicSecret?.body?.result?.secret;
  let login = null;
  let loginContinue = null;
  let grant = null;
  let callback = null;
  let currentUser = null;
  if (typeof loginSecret === 'string') {
    login = await request(authBase, jar, 'POST', API + '/login', {
      headers: { 'content-type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({
        username: credentials.username,
        password: encryptPassword(credentials.password, loginSecret),
        'remember-me': 'false',
      }).toString(),
    });
    if (login.body?.success === true) {
      loginContinue = await request(authBase, jar, 'GET', API + '/login/continue');
      if (loginContinue.location) {
        grant = await request(authBase, jar, 'GET', loginContinue.location, html);
      }
      if (grant?.location) {
        callback = await request(ucBase, jar, 'GET', grant.location, html);
      }
      if (callback) {
        currentUser = await request(ucBase, jar, 'GET', API + '/session/current_user');
      }
    }
  }
  const username = currentUser?.body?.result?.username ?? null;
  record('login', {
    startStatus: start.httpStatus,
    authorizeStatus: authorize?.httpStatus ?? null,
    publicSecretStatus: publicSecret?.httpStatus ?? null,
    loginStatus: login?.httpStatus ?? null,
    loginContinueStatus: loginContinue?.httpStatus ?? null,
    grantStatus: grant?.httpStatus ?? null,
    callbackStatus: callback?.httpStatus ?? null,
    callbackPath: callback?.location ? normalizeLocation(callback.location, ucBase, bases)?.pathname : null,
    currentUserStatus: currentUser?.httpStatus ?? null,
    authenticatedUser: username,
    sessionSlots: sessionCookieSlots(jar.get(SESSION_COOKIE)),
  });
  check('UC OIDC login establishes the UC session used by CAS', start.httpStatus === 302 && authorize?.httpStatus === 302 && publicSecret?.httpStatus === 200 && login?.body?.success === true && grant?.httpStatus === 302 && callback?.httpStatus === 302 && currentUser?.httpStatus === 200 && username === credentials.username, 'start=' + start.httpStatus + ' authorize=' + authorize?.httpStatus + ' login=' + login?.httpStatus + ' grant=' + grant?.httpStatus + ' callback=' + callback?.httpStatus + ' user=' + username);
  if (username !== credentials.username) {
    return finish();
  }
  observations.authenticatedUser = username;
  observations.protocol = 'CAS';

  const casLogin = async (stepName) => {
    const response = await request(ucBase, jar, 'GET', withQuery(CAS_BASE + '/login', { service: FIXTURE.serviceUrl }), html);
    const location = normalizeLocation(response.location, ucBase, flowBases);
    const rawTicket = response.location ? new URL(response.location, ucBase).searchParams.get('ticket') : null;
    const validTicket = typeof rawTicket === 'string' && /^ST-[A-Za-z0-9]{48}$/.test(rawTicket);
    record(stepName, {
      httpStatus: response.httpStatus,
      location,
      cookieChanges: response.cookieChanges,
      sessionCookieChanged: response.sessionCookieChanged,
      sessionCookieSlots: sessionCookieSlots(jar.get(SESSION_COOKIE)),
    });
    check(stepName + ' redirects to the registered service with an ST ticket', response.httpStatus === 302 && location?.origin === '<app>' && location?.pathname === new URL(FIXTURE.serviceUrl).pathname && locationHasParam(location, 'ticket', '<service_ticket>') && validTicket, 'status=' + response.httpStatus + ' origin=' + location?.origin + ' path=' + location?.pathname + ' ticketFormat=' + validTicket);
    return validTicket ? rawTicket : null;
  };

  const casValidation = async (stepName, suffix, params) => {
    const response = await request(ucBase, jar, 'GET', withQuery(CAS_BASE + suffix, params));
    const parsed = parseCasResponse(response.text);
    record(stepName, {
      httpStatus: response.httpStatus,
      contentType: response.contentType,
      cas: normalizeCasResponse(parsed, flowBases),
      cookieChanges: response.cookieChanges,
    });
    return { response, parsed };
  };

  const casValidateV1 = async (stepName, ticket) => {
    const response = await request(ucBase, jar, 'GET', withQuery(CAS_BASE + '/validate', { service: FIXTURE.serviceUrl, ticket }));
    record(stepName, {
      httpStatus: response.httpStatus,
      contentType: response.contentType,
      text: response.text,
      cookieChanges: response.cookieChanges,
    });
    return response;
  };

  const st1 = await casLogin('casLoginServiceValidate');
  if (st1) {
    const ticketTtlMs = await redisPttl('brainid:protocol:cas:ticket:' + sha256Hex(st1));
    const ticketTtlBucketSeconds = Math.round(ticketTtlMs / 5000) * 5;
    record('casTicketTtl', { bucketSeconds: ticketTtlBucketSeconds });
    check('the issued service ticket TTL is the configured 60 seconds', ticketTtlBucketSeconds === FIXTURE.ticketTtlSeconds, 'bucketSeconds=' + ticketTtlBucketSeconds);
    const validated = await casValidation('serviceValidate', '/serviceValidate', { service: FIXTURE.serviceUrl, ticket: st1 });
    check('serviceValidate returns an authenticationSuccess for parsonbyte', validated.parsed.kind === 'authenticationSuccess' && validated.parsed.user === credentials.username, 'kind=' + validated.parsed.kind + ' user=' + validated.parsed.user);
    const replay = await casValidation('serviceValidateReplay', '/serviceValidate', { service: FIXTURE.serviceUrl, ticket: st1 });
    check('a consumed service ticket is rejected on replay', replay.parsed.kind === 'authenticationFailure' && replay.parsed.code === 'INVALID_TICKET', 'kind=' + replay.parsed.kind + ' code=' + replay.parsed.code);
  }

  const st2 = await casLogin('casLoginP3');
  if (st2) {
    const p3 = await casValidation('p3ServiceValidate', '/p3/serviceValidate', { service: FIXTURE.serviceUrl, ticket: st2 });
    check('p3/serviceValidate returns the user and CAS attributes', p3.parsed.kind === 'authenticationSuccess' && p3.parsed.user === credentials.username && p3.parsed.attributes.username === credentials.username && typeof p3.parsed.attributes.userId === 'string' && p3.parsed.attributes.userId.length > 0, 'kind=' + p3.parsed.kind + ' attributes=' + Object.keys(p3.parsed.attributes || {}).join(','));
  }

  if (pair.peerUcBase) {
    const stCross = await casLogin('casLoginCrossServer');
    if (stCross) {
      const peerResponse = await request(pair.peerUcBase, new CookieJar(), 'GET', withQuery(CAS_BASE + '/serviceValidate', { service: FIXTURE.serviceUrl, ticket: stCross }));
      const parsedPeer = parseCasResponse(peerResponse.text);
      record('crossServiceValidate', { httpStatus: peerResponse.httpStatus, contentType: peerResponse.contentType, cas: normalizeCasResponse(parsedPeer, flowBases) });
      check('the other implementation validates the shared-Redis service ticket', peerResponse.httpStatus === 200 && parsedPeer.kind === 'authenticationSuccess' && parsedPeer.user === credentials.username, 'status=' + peerResponse.httpStatus + ' kind=' + parsedPeer.kind);
      const localAfterPeer = await casValidation('serviceValidateAfterCrossServer', '/serviceValidate', { service: FIXTURE.serviceUrl, ticket: stCross });
      check('the local implementation sees the ticket consumed by its peer', localAfterPeer.parsed.kind === 'authenticationFailure' && localAfterPeer.parsed.code === 'INVALID_TICKET', 'kind=' + localAfterPeer.parsed.kind + ' code=' + localAfterPeer.parsed.code);
    }
  }

  const st3 = await casLogin('casLoginValidate');
  if (st3) {
    const v1 = await casValidateV1('validateV1', st3);
    check('legacy /validate returns no for a valid ticket (Java short-circuit parity)', v1.httpStatus === 200 && v1.text === 'no\n\n', 'status=' + v1.httpStatus + ' text=' + JSON.stringify(v1.text));
    const v1Replay = await casValidateV1('validateV1Replay', st3);
    check('legacy /validate returns no after ticket reuse', v1Replay.httpStatus === 200 && v1Replay.text === 'no\n\n', 'status=' + v1Replay.httpStatus);
    const afterV1 = await casValidation('serviceValidateAfterLegacyValidate', '/serviceValidate', { service: FIXTURE.serviceUrl, ticket: st3 });
    check('legacy /validate consumed the service ticket', afterV1.parsed.kind === 'authenticationFailure' && afterV1.parsed.code === 'INVALID_TICKET', 'kind=' + afterV1.parsed.kind + ' code=' + afterV1.parsed.code);
  }

  const unknown = await casValidation('serviceValidateUnknownTicket', '/serviceValidate', { service: FIXTURE.serviceUrl, ticket: 'ST-unknown' });
  check('an unknown service ticket yields INVALID_TICKET XML', unknown.parsed.kind === 'authenticationFailure' && unknown.parsed.code === 'INVALID_TICKET', 'kind=' + unknown.parsed.kind + ' code=' + unknown.parsed.code);
  const invalidService = await casValidation('serviceValidateInvalidService', '/serviceValidate', { service: 'https://evil.example.test/cas', ticket: 'ST-unknown' });
  check('an unregistered service yields INVALID_SERVICE XML', invalidService.parsed.kind === 'authenticationFailure' && invalidService.parsed.code === 'INVALID_SERVICE', 'kind=' + invalidService.parsed.kind + ' code=' + invalidService.parsed.code);
  const missing = await casValidation('serviceValidateMissingTicket', '/serviceValidate', { service: FIXTURE.serviceUrl });
  check('a missing ticket yields INVALID_REQUEST XML', missing.parsed.kind === 'authenticationFailure' && missing.parsed.code === 'INVALID_REQUEST', 'kind=' + missing.parsed.kind + ' code=' + missing.parsed.code);

  const st4 = await casLogin('casLoginProxy');
  if (st4) {
    callbackServer.events.length = 0;
    const proxied = await casValidation('proxyServiceValidate', '/serviceValidate', { service: FIXTURE.serviceUrl, ticket: st4, pgtUrl: FIXTURE.pgtCallbackUrl });
    const pgtIou = proxied.parsed.proxyGrantingTicket || null;
    const call = callbackServer.events[0] || {};
    const pgtId = call.pgtId || null;
    const pgtTtlMs = pgtId ? await redisPttl('brainid:protocol:cas:pgt:' + sha256Hex(pgtId)) : -1;
    const pgtTtlBucketSeconds = Math.round(pgtTtlMs / 60000) * 60;
    record('pgtCallback', {
      calls: callbackServer.events.length,
      method: call.method ?? null,
      path: call.path ?? null,
      queryKeys: call.queryKeys ?? [],
      pgtIdPrefix: typeof pgtId === 'string' ? pgtId.split('-')[0] + '-' : null,
      pgtIouMatches: Boolean(pgtIou) && call.pgtIou === pgtIou,
      pgtTtlBucketSeconds,
    });
    check('the proxy granting ticket TTL is the configured 8 hours', pgtTtlBucketSeconds === FIXTURE.pgtTtlSeconds, 'bucketSeconds=' + pgtTtlBucketSeconds);
    const pgtIouValid = typeof pgtIou === 'string' && /^PGTIOU-[A-Za-z0-9]{48}$/.test(pgtIou);
    const pgtIdValid = typeof pgtId === 'string' && /^PGT-[A-Za-z0-9]{48}$/.test(pgtId);
    check('serviceValidate with pgtUrl returns a PGTIOU and validates the callback', proxied.parsed.kind === 'authenticationSuccess' && pgtIouValid && callbackServer.events.length === 1 && call.method === 'GET' && call.path === new URL(FIXTURE.pgtCallbackUrl).pathname && call.pgtIou === pgtIou && pgtIdValid, 'kind=' + proxied.parsed.kind + ' calls=' + callbackServer.events.length + ' pgtIouFormat=' + pgtIouValid + ' pgtIdFormat=' + pgtIdValid);
    if (pgtIdValid) {
      const proxyResponse = await request(ucBase, jar, 'GET', withQuery(CAS_BASE + '/proxy', { pgt: pgtId, targetService: FIXTURE.targetService }));
      const parsedProxy = parseCasResponse(proxyResponse.text);
      record('casProxy', {
        httpStatus: proxyResponse.httpStatus,
        contentType: proxyResponse.contentType,
        cas: normalizeCasResponse(parsedProxy, flowBases),
        cookieChanges: proxyResponse.cookieChanges,
      });
      const proxyTicket = parsedProxy.proxyTicket || null;
      const proxyTicketValid = typeof proxyTicket === 'string' && /^PT-[A-Za-z0-9]{48}$/.test(proxyTicket);
      check('casProxy issues a proxy ticket for the registered target service', proxyResponse.httpStatus === 200 && parsedProxy.kind === 'proxySuccess' && proxyTicketValid, 'status=' + proxyResponse.httpStatus + ' kind=' + parsedProxy.kind);
      if (proxyTicketValid) {
        const proxyValidated = await casValidation('proxyValidate', '/proxyValidate', { service: FIXTURE.targetService, ticket: proxyTicket });
        check('proxyValidate accepts a proxy ticket and returns the proxy chain', proxyValidated.parsed.kind === 'authenticationSuccess' && proxyValidated.parsed.user === credentials.username && proxyValidated.parsed.proxies.length === 1 && proxyValidated.parsed.proxies[0] === FIXTURE.serviceUrl, 'kind=' + proxyValidated.parsed.kind + ' proxies=' + (proxyValidated.parsed.proxies || []).length);
        const proxyReplay = await casValidation('proxyValidateReplay', '/proxyValidate', { service: FIXTURE.targetService, ticket: proxyTicket });
        check('a consumed proxy ticket is rejected on replay', proxyReplay.parsed.kind === 'authenticationFailure' && proxyReplay.parsed.code === 'INVALID_TICKET', 'kind=' + proxyReplay.parsed.kind + ' code=' + proxyReplay.parsed.code);
      }
    }
  }

  const logout = await request(ucBase, jar, 'GET', withQuery(CAS_BASE + '/logout', { service: FIXTURE.serviceUrl }), html);
  const logoutLocation = normalizeLocation(logout.location, ucBase, flowBases);
  record('casLogout', {
    httpStatus: logout.httpStatus,
    location: logoutLocation,
    cookieChanges: logout.cookieChanges,
    sessionCookieChanged: logout.sessionCookieChanged,
    sessionCookieSlots: sessionCookieSlots(jar.get(SESSION_COOKIE)),
  });
  check('CAS logout redirects to the allowed service', logout.httpStatus === 302 && logoutLocation?.origin === '<app>' && logoutLocation?.pathname === '/cas/service' && !logoutLocation.params.some(([key]) => key === 'ticket'), 'status=' + logout.httpStatus + ' origin=' + logoutLocation?.origin + ' path=' + logoutLocation?.pathname);

  const afterLogoutStatus = await request(ucBase, jar, 'GET', API + '/session/current_status');
  record('ucAfterCasLogoutStatus', { httpStatus: afterLogoutStatus.httpStatus, body: normalizeBody(afterLogoutStatus.body) });
  check('the UC session is anonymous after CAS logout', afterLogoutStatus.httpStatus === 200 && afterLogoutStatus.body?.result?.authenticated === false, 'status=' + afterLogoutStatus.httpStatus + ' authenticated=' + afterLogoutStatus.body?.result?.authenticated);

  const afterLogoutUser = await request(ucBase, jar, 'GET', API + '/session/current_user');
  record('ucAfterCasLogoutCurrentUser', { httpStatus: afterLogoutUser.httpStatus, body: normalizeBody(afterLogoutUser.body) });
  check('UC current_user is 401 after CAS logout', afterLogoutUser.httpStatus === 401, 'status=' + afterLogoutUser.httpStatus);

  const afterLogoutLogin = await request(ucBase, jar, 'GET', withQuery(CAS_BASE + '/login', { service: FIXTURE.serviceUrl }), html);
  const afterLogoutLocation = normalizeLocation(afterLogoutLogin.location, ucBase, flowBases);
  record('casLoginAfterLogoutHtml', { httpStatus: afterLogoutLogin.httpStatus, location: afterLogoutLocation });
  check('CAS login after logout redirects back to the UC login page', afterLogoutLogin.httpStatus === 302 && afterLogoutLocation?.origin === '<uc>' && afterLogoutLocation?.pathname === '/login', 'status=' + afterLogoutLogin.httpStatus + ' origin=' + afterLogoutLocation?.origin + ' path=' + afterLogoutLocation?.pathname);

  const anonymousLogout = await request(ucBase, new CookieJar(), 'GET', CAS_BASE + '/logout', html);
  const anonymousLogoutLocation = normalizeLocation(anonymousLogout.location, ucBase, flowBases);
  record('casLogoutAnonymous', { httpStatus: anonymousLogout.httpStatus, location: anonymousLogoutLocation });
  check('anonymous CAS logout without service redirects to the UC login page', anonymousLogout.httpStatus === 302 && anonymousLogoutLocation?.origin === '<uc>' && anonymousLogoutLocation?.pathname === '/login', 'status=' + anonymousLogout.httpStatus + ' origin=' + anonymousLogoutLocation?.origin + ' path=' + anonymousLogoutLocation?.pathname);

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
      '*' + args.length + '\r\n' +
      args.map((argument) => {
        const text = String(argument);
        return '$' + Buffer.byteLength(text) + '\r\n' + text + '\r\n';
      }).join('');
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

function sha256Hex(value) {
  return crypto.createHash('sha256').update(value).digest('hex');
}

async function redisPttl(key) {
  const host = process.env.BRAINID_E2E_REDIS_HOST || process.env.SPRING_DATA_REDIS_HOST || 'localhost';
  const port = process.env.BRAINID_E2E_REDIS_PORT || process.env.SPRING_DATA_REDIS_PORT || '6379';
  const db = process.env.BRAINID_E2E_REDIS_DB || process.env.SPRING_DATA_REDIS_DATABASE || '9';
  const password = process.env.BRAINID_E2E_REDIS_PASSWORD || '';
  const client = await RespConnection.open({ host, port, db, password });
  try {
    return Number(await client.command('PTTL', key));
  } finally {
    client.close();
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
    console.error('e2e-cas-flow: Redis guard unavailable (' + error.message + '); login failure/rate-limit counters are not restored.');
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
    console.error('e2e-cas-flow: Redis guard failed (' + error.message + '); continuing without it');
    return run();
  }
  try {
    return await run();
  } finally {
    try {
      await restoreCounters(client, snapshot);
    } catch (error) {
      console.error('e2e-cas-flow: restoring Redis counters failed: ' + error.message);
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
  if (pairs.length === 2) {
    pairs[0].peerUcBase = pairs[1].ucBase;
    pairs[1].peerUcBase = pairs[0].ucBase;
  }
  const credentials = {
    username: process.env.BRAINID_E2E_ADMIN_USERNAME || DEFAULT_USERNAME,
    password: process.env.BRAINID_E2E_ADMIN_PASSWORD || DEFAULT_PASSWORD,
  };
  const callbackServer = await startPgtCallbackServer(FIXTURE.callbackPort);
  let outcomes;
  try {
    outcomes = await withRedisGuard(async () => {
      const results = [];
      for (const pair of pairs) {
        results.push(await runFlow(pair, credentials, callbackServer));
      }
      return results;
    });
  } finally {
    await callbackServer.close();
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
  const summary = {
    match,
    comparedSteps: Object.keys(java.steps).filter((step) => step in rust.steps),
    baseUrls: {
      java: { auth: java.baseUrls.auth, uc: java.baseUrls.uc },
      rust: { auth: rust.baseUrls.auth, uc: rust.baseUrls.uc },
    },
    observations: { java: java.observations, rust: rust.observations },
    checks: { java: java.checks, rust: rust.checks },
    diffs,
  };
  console.log(JSON.stringify(summary, null, 2));
  process.exitCode = match ? 0 : 1;
}

main().catch((error) => {
  console.error('e2e-cas-flow: ' + (error && error.stack ? error.stack : error));
  process.exit(1);
});
