#!/usr/bin/env node
// Scripted Java-vs-Rust end-to-end proof for the hosted UC JWT and SAML endpoints.
// It logs in through the real UC OIDC client chain, issues a JWT SSO token and checks its
// signature/claims/Redis layout, tests JWT SLO, then drives SAML metadata, AuthnRequest SSO,
// response signature/claims, replay protection, SLO init, SLO request/response and logout.
// Node built-ins only. It never prints tokens, secrets, session ids or authorization ids.
import crypto from 'node:crypto';
import zlib from 'node:zlib';
import net from 'node:net';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { FIXTURE } from './e2e-jwt-fixture.mjs';

const API = '/apis/brainid.tolim.cn/v1';
const JWT_BASE = API + '/authorize/jwt/' + FIXTURE.jwt.appCode;
const SAML_BASE = API + '/authorize/saml/' + FIXTURE.saml.appCode;
const CSRF_COOKIE = '__Host-Csrf-Cookie-9gw1t3s3';
const SESSION_COOKIE = '__Secure-Session-Cookie-44wiygwj';
const ACCEPT_HTML = 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8';
const DEFAULT_USERNAME = 'parsonbyte';
const DEFAULT_PASSWORD = 'Brainid@2026';
const GUARD_PATTERNS = ['brainid:auth:login_failure:*', 'brainid:rate_limit:login:*'];
const SP_ORIGIN = new URL(FIXTURE.saml.acsUrl).origin;
const JWT_TARGET_URL = FIXTURE.jwt.targetLinkUrl + '?from=jwt-e2e';
const SAML_PROTOCOL_NS = 'urn:oasis:names:tc:SAML:2.0:protocol';
const SAML_ASSERTION_NS = 'urn:oasis:names:tc:SAML:2.0:assertion';
const DSIG_NS = 'http://www.w3.org/2000/09/xmldsig#';
const SAML_SUCCESS = 'urn:oasis:names:tc:SAML:2.0:status:Success';
const NAMEID_UNSPECIFIED = 'urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified';
const REDIRECT_BINDING = 'urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect';
const POST_BINDING = 'urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST';
const RSA_SHA256_URI = 'http://www.w3.org/2001/04/xmldsig-more#rsa-sha256';

function usage() {
  return [
    'Usage: node rust/scripts/e2e-jwt-flow.mjs <auth-url> <uc-url>',
    '       node rust/scripts/e2e-jwt-flow.mjs <java-auth-url> <java-uc-url> <rust-auth-url> <rust-uc-url>',
    '',
    'Seed the fixtures first with node rust/scripts/e2e-jwt-seed.mjs and remove them with --cleanup.',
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
  if (key === 'service' || key === 'targetService' || key === 'pgtUrl') {
    return replaceBases(value, bases);
  }
  if (key === 'target_url' || key === 'post_logout_redirect_uri') {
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

function decodeXmlEntities(value) {
  return String(value).replace(/&(?:#x([0-9a-fA-F]+)|#([0-9]+)|(lt|gt|amp|quot|apos));/g, (match, hex, dec, name) => {
    if (hex !== undefined) return String.fromCodePoint(parseInt(hex, 16));
    if (dec !== undefined) return String.fromCodePoint(parseInt(dec, 10));
    if (name === 'lt') return '<';
    if (name === 'gt') return '>';
    if (name === 'amp') return '&';
    if (name === 'quot') return '"';
    if (name === 'apos') return "'";
    return match;
  });
}

function sha256Hex(value) {
  return crypto.createHash('sha256').update(value).digest('hex');
}

function bucket(ms, stepSeconds) {
  return Math.round(Number(ms) / (stepSeconds * 1000)) * stepSeconds;
}

function signedSamlQuery(parameter, messageXml, relayState, material) {
  const encoded = zlib.deflateRawSync(Buffer.from(messageXml)).toString('base64');
  const params = new URLSearchParams();
  params.set(parameter, encoded);
  if (relayState !== undefined && relayState !== null) params.set('RelayState', relayState);
  params.set('SigAlg', RSA_SHA256_URI);
  const signed = params.toString();
  const signature = crypto.sign('RSA-SHA256', Buffer.from(signed, 'utf8'), material.spPrivateKey).toString('base64');
  return signed + '&Signature=' + encodeURIComponent(signature);
}

function parseHtmlForm(htmlText) {
  const action = (htmlText.match(/<form[^>]*action="([^"]*)"/i) || [])[1];
  const method = (htmlText.match(/<form[^>]*method="([^"]*)"/i) || [])[1];
  const inputs = {};
  for (const match of htmlText.matchAll(/<input[^>]*name="([^"]*)"[^>]*value="([^"]*)"/g)) {
    inputs[match[1]] = decodeXml(match[2]);
  }
  return { action: action === undefined ? null : decodeXml(action), method: method === undefined ? null : method, inputs };
}

function parseJwt(token) {
  try {
    const parts = String(token).split('.');
    if (parts.length !== 3) return null;
    return {
      header: JSON.parse(Buffer.from(parts[0], 'base64url').toString('utf8')),
      claims: JSON.parse(Buffer.from(parts[1], 'base64url').toString('utf8')),
    };
  } catch {
    return null;
  }
}

function verifyJwtSignature(token, publicKey) {
  try {
    const parts = String(token).split('.');
    if (parts.length !== 3) return false;
    return crypto.verify('RSA-SHA256', Buffer.from(parts[0] + '.' + parts[1]), publicKey, Buffer.from(parts[2], 'base64url'));
  } catch {
    return false;
  }
}

function tamperChecks(token, publicKey) {
  const parts = String(token).split('.');
  let claimsTampered = false;
  let signatureTampered = false;
  let algorithmNone = false;
  try {
    const claims = JSON.parse(Buffer.from(parts[1], 'base64url').toString('utf8'));
    claims.sub = String(claims.sub) + '-tampered';
    const payload = Buffer.from(JSON.stringify(claims)).toString('base64url');
    claimsTampered = verifyJwtSignature(parts[0] + '.' + payload + '.' + parts[2], publicKey);
  } catch {
    claimsTampered = true;
  }
  try {
    const signature = parts[2];
    const middle = signature[10];
    const changed = signature.slice(0, 10) + (middle === 'A' ? 'B' : 'A') + signature.slice(11);
    signatureTampered = verifyJwtSignature(parts[0] + '.' + parts[1] + '.' + changed, publicKey);
  } catch {
    signatureTampered = true;
  }
  try {
    const header = Buffer.from(JSON.stringify({ alg: 'none', typ: 'JWT' })).toString('base64url');
    algorithmNone = verifyJwtSignature(header + '.' + parts[1] + '.', publicKey);
  } catch {
    algorithmNone = true;
  }
  return { genuine: verifyJwtSignature(token, publicKey), claimsTampered, signatureTampered, algorithmNone };
}

// --- Minimal XML parser + exclusive c14n for SAML signature verification ---

function parseXml(xml) {
  let index = 0;
  const length = xml.length;
  let root = null;
  const stack = [];
  while (index < length) {
    if (xml[index] === '<') {
      if (xml.startsWith('<?', index)) {
        index = xml.indexOf('?>', index) + 2;
        continue;
      }
      if (xml.startsWith('<!--', index)) {
        index = xml.indexOf('-->', index) + 3;
        continue;
      }
      if (xml.startsWith('<![CDATA[', index)) {
        const end = xml.indexOf(']]>', index);
        const text = xml.slice(index + 9, end);
        if (stack.length && text.length) stack[stack.length - 1].children.push({ type: 'text', value: text });
        index = end + 3;
        continue;
      }
      if (xml.startsWith('</', index)) {
        const close = xml.indexOf('>', index);
        stack.pop();
        index = close + 1;
        continue;
      }
      let cursor = index + 1;
      let quote = null;
      for (; cursor < length; cursor += 1) {
        const ch = xml[cursor];
        if (quote) {
          if (ch === quote) quote = null;
        } else if (ch === '"' || ch === "'") {
          quote = ch;
        } else if (ch === '>') {
          break;
        }
      }
      let inner = xml.slice(index + 1, cursor);
      const selfClosing = inner.endsWith('/');
      if (selfClosing) inner = inner.slice(0, -1);
      const nameMatch = inner.match(/^([^\s]+)/);
      const qname = nameMatch[1];
      const attrs = [];
      const rest = inner.slice(qname.length);
      const attrRe = /([^\s=]+)\s*=\s*("([^"]*)"|'([^']*)')/g;
      let attrMatch;
      while ((attrMatch = attrRe.exec(rest)) !== null) {
        attrs.push({ name: attrMatch[1], value: decodeXmlEntities(attrMatch[3] !== undefined ? attrMatch[3] : attrMatch[4]) });
      }
      const element = { type: 'element', qname, attrs, children: [], nsMap: new Map() };
      if (stack.length > 0) {
        stack[stack.length - 1].children.push(element);
      } else {
        root = element;
      }
      if (!selfClosing) stack.push(element);
      index = cursor + 1;
      continue;
    }
    let next = xml.indexOf('<', index);
    if (next < 0) next = length;
    const text = decodeXmlEntities(xml.slice(index, next));
    if (text.length > 0 && stack.length > 0) {
      stack[stack.length - 1].children.push({ type: 'text', value: text });
    }
    index = next;
  }
  return root;
}

function prepareNamespaces(element, inherited = new Map()) {
  const nsMap = new Map(inherited);
  for (const attr of element.attrs) {
    if (attr.name === 'xmlns') {
      nsMap.set('', attr.value);
    } else if (attr.name.startsWith('xmlns:')) {
      nsMap.set(attr.name.slice(6), attr.value);
    }
  }
  element.nsMap = nsMap;
  const colon = element.qname.indexOf(':');
  element.prefix = colon >= 0 ? element.qname.slice(0, colon) : '';
  element.local = colon >= 0 ? element.qname.slice(colon + 1) : element.qname;
  element.nsUri = nsMap.get(element.prefix) || '';
  for (const child of element.children) {
    if (child.type === 'element') prepareNamespaces(child, nsMap);
  }
}

function escapeXmlAttribute(value) {
  return String(value)
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('"', '&quot;')
    .replaceAll('\t', '&#x9;')
    .replaceAll('\n', '&#xA;')
    .replaceAll('\r', '&#xD;');
}

function escapeXmlText(value) {
  return String(value)
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('\r', '&#xD;');
}

function exclusiveC14n(element, options = {}) {
  const skip = options.skip || null;
  const inclusivePrefixes = (options.inclusivePrefixes || []).filter(Boolean);
  const parts = [];
  function write(el, rendered) {
    if (el === skip) return;
    parts.push('<', el.prefix ? el.prefix + ':' + el.local : el.local);
    const namespaces = new Map();
    if (el.nsUri) namespaces.set(el.prefix, el.nsUri);
    for (const attr of el.attrs) {
      if (attr.name === 'xmlns' || attr.name.startsWith('xmlns:')) continue;
      const colon = attr.name.indexOf(':');
      if (colon > 0) {
        const prefix = attr.name.slice(0, colon);
        const uri = el.nsMap.get(prefix);
        if (uri) namespaces.set(prefix, uri);
      }
    }
    for (const prefix of inclusivePrefixes) {
      if (el.nsMap.has(prefix)) namespaces.set(prefix, el.nsMap.get(prefix));
    }
    let current = rendered;
    for (const prefix of [...namespaces.keys()].sort()) {
      const uri = namespaces.get(prefix);
      if (current.get(prefix) === uri) continue;
      parts.push(prefix === '' ? ' xmlns="' : ' xmlns:' + prefix + '="', escapeXmlAttribute(uri), '"');
      if (current === rendered) current = new Map(rendered);
      current.set(prefix, uri);
    }
    if (el.prefix === '') {
      const declared = current.get('') || '';
      if (declared !== (el.nsUri || '')) {
        parts.push(' xmlns="', escapeXmlAttribute(el.nsUri || ''), '"');
        if (current === rendered) current = new Map(rendered);
        current.set('', el.nsUri || '');
      }
    }
    const attributes = el.attrs
      .filter((attr) => attr.name !== 'xmlns' && !attr.name.startsWith('xmlns:'))
      .map((attr) => {
        const colon = attr.name.indexOf(':');
        const prefix = colon >= 0 ? attr.name.slice(0, colon) : '';
        const local = colon >= 0 ? attr.name.slice(colon + 1) : attr.name;
        const ns = prefix ? (el.nsMap.get(prefix) || '') : '';
        return { ns, local, name: attr.name, value: attr.value };
      })
      .sort((left, right) => {
        if (left.ns !== right.ns) return left.ns < right.ns ? -1 : 1;
        if (left.local !== right.local) return left.local < right.local ? -1 : 1;
        return 0;
      });
    for (const attr of attributes) {
      parts.push(' ', attr.name, '="', escapeXmlAttribute(attr.value), '"');
    }
    parts.push('>');
    for (const child of el.children) {
      if (child.type === 'element') {
        write(child, current);
      } else {
        parts.push(escapeXmlText(child.value));
      }
    }
    parts.push('</', el.prefix ? el.prefix + ':' + el.local : el.local, '>');
  }
  write(element, new Map());
  return parts.join('');
}

function childElements(element, local, nsUri) {
  return element.children.filter((child) =>
    child.type === 'element' &&
    (local === null || child.local === local) &&
    (nsUri === null || child.nsUri === nsUri));
}

function firstChild(element, local, nsUri) {
  return childElements(element, local, nsUri)[0] || null;
}

function descendElements(element, local, nsUri, acc = []) {
  for (const child of element.children) {
    if (child.type !== 'element') continue;
    if ((local === null || child.local === local) && (nsUri === null || child.nsUri === nsUri)) acc.push(child);
    descendElements(child, local, nsUri, acc);
  }
  return acc;
}

function firstDescendant(element, local, nsUri) {
  return descendElements(element, local, nsUri)[0] || null;
}

function elementText(element) {
  if (!element) return '';
  return element.children.filter((child) => child.type === 'text').map((child) => child.value).join('');
}

function elementAttr(element, name) {
  if (!element) return null;
  const found = element.attrs.find((attr) => attr.name === name);
  return found ? found.value : null;
}

function findElementById(element, id, acc = []) {
  if (element.attrs.some((attr) => attr.name === 'ID' && attr.value === id)) return element;
  for (const child of element.children) {
    if (child.type !== 'element') continue;
    const found = findElementById(child, id);
    if (found) return found;
  }
  return null;
}

function deltaSeconds(later, earlier) {
  return Math.round((Date.parse(later) - Date.parse(earlier)) / 1000);
}

function verifySamlXmlSignature(root, assertion, signature, material) {
  if (!signature) {
    return { present: false, signatureValid: false, digestValid: false, certificateMatches: false, covered: null };
  }
  const signedInfo = firstChild(signature, 'SignedInfo', DSIG_NS);
  const signatureValue = elementText(firstChild(signature, 'SignatureValue', DSIG_NS)).replace(/\s+/g, '');
  let signatureValid = false;
  if (signedInfo) {
    try {
      const canonicalSignedInfo = exclusiveC14n(signedInfo);
      signatureValid = crypto.verify(
        'RSA-SHA256',
        Buffer.from(canonicalSignedInfo, 'utf8'),
        material.samlCertPublicKey,
        Buffer.from(signatureValue, 'base64'),
      );
    } catch {
      signatureValid = false;
    }
  }
  let digestValid = false;
  let covered = null;
  if (signedInfo) {
    const reference = firstChild(signedInfo, 'Reference', DSIG_NS);
    const uri = elementAttr(reference, 'URI') || '';
    const id = uri.startsWith('#') ? uri.slice(1) : '';
    const referenced = findElementById(root, id);
    if (referenced) {
      covered = referenced === assertion ? 'assertion' : referenced === root ? 'response' : 'other';
      const inclusivePrefixes = [];
      for (const transform of descendElements(reference, 'Transform', DSIG_NS)) {
        const inclusive = firstChild(transform, 'InclusiveNamespaces', null);
        if (inclusive) {
          const list = elementAttr(inclusive, 'PrefixList') || '';
          inclusivePrefixes.push(...list.split(/\s+/).filter(Boolean));
        }
      }
      const canonicalReferenced = exclusiveC14n(referenced, { skip: signature, inclusivePrefixes });
      const digest = crypto.createHash('sha256').update(canonicalReferenced, 'utf8').digest('base64');
      const declared = elementText(firstChild(reference, 'DigestValue', DSIG_NS)).replace(/\s+/g, '');
      digestValid = digest === declared;
    }
  }
  const certificateText = elementText(firstDescendant(signature, 'X509Certificate', DSIG_NS)).replace(/\s+/g, '');
  return {
    present: true,
    signatureValid,
    digestValid,
    certificateMatches: certificateText === material.samlCertificateDerBase64,
    covered,
    signatureMethod: elementAttr(firstChild(signedInfo, 'SignatureMethod', DSIG_NS), 'Algorithm'),
    digestMethod: elementAttr(firstChild(firstChild(signedInfo, 'Reference', DSIG_NS), 'DigestMethod', DSIG_NS), 'Algorithm'),
  };
}

function parseSamlResponse(xml, requestId, material, flowBases, username, userId) {
  const root = parseXml(xml);
  if (!root) return { root: null };
  prepareNamespaces(root);
  const assertion = firstChild(root, 'Assertion', SAML_ASSERTION_NS);
  const signature =
    (assertion && firstChild(assertion, 'Signature', DSIG_NS)) || firstChild(root, 'Signature', DSIG_NS);
  const signatureInfo = verifySamlXmlSignature(root, assertion, signature, material);
  if (!assertion) {
    return { root: root.local, signature: signatureInfo };
  }
  const subject = firstChild(assertion, 'Subject', SAML_ASSERTION_NS);
  const nameId = firstChild(subject, 'NameID', SAML_ASSERTION_NS);
  const confirmation = firstChild(subject, 'SubjectConfirmation', SAML_ASSERTION_NS);
  const confirmationData = confirmation ? firstChild(confirmation, 'SubjectConfirmationData', SAML_ASSERTION_NS) : null;
  const conditions = firstChild(assertion, 'Conditions', SAML_ASSERTION_NS);
  const audience = firstDescendant(assertion, 'Audience', SAML_ASSERTION_NS);
  const authnStatement = firstChild(assertion, 'AuthnStatement', SAML_ASSERTION_NS);
  const authnContextRef = firstDescendant(assertion, 'AuthnContextClassRef', SAML_ASSERTION_NS);
  const attributeStatement = firstChild(assertion, 'AttributeStatement', SAML_ASSERTION_NS);
  const attributes = {};
  if (attributeStatement) {
    for (const attribute of childElements(attributeStatement, 'Attribute', SAML_ASSERTION_NS)) {
      const name = elementAttr(attribute, 'Name');
      const valueEl = firstChild(attribute, 'AttributeValue', SAML_ASSERTION_NS);
      let value = elementText(valueEl);
      if (value === userId) value = '<user-id>';
      if (value === username) value = '<username>';
      attributes[name] = value;
    }
  }
  const assertionIssueInstant = elementAttr(assertion, 'IssueInstant');
  const statusCode = firstDescendant(root, 'StatusCode', SAML_PROTOCOL_NS);
  const assertionId = elementAttr(assertion, 'ID') || '';
  return {
    root: root.local,
    version: elementAttr(root, 'Version'),
    destination: replaceBases(elementAttr(root, 'Destination') || '', flowBases),
    issuer: replaceBases(elementText(firstChild(root, 'Issuer', SAML_ASSERTION_NS)), flowBases),
    inResponseToMatches: elementAttr(root, 'InResponseTo') === requestId,
    status: elementAttr(statusCode, 'Value'),
    hasEncryptedAssertion: childElements(root, 'EncryptedAssertion', SAML_ASSERTION_NS).length > 0,
    assertion: {
      idFormatValid: /^_.+/.test(assertionId),
      version: elementAttr(assertion, 'Version'),
      issuer: replaceBases(elementText(firstChild(assertion, 'Issuer', SAML_ASSERTION_NS)), flowBases),
      nameIdFormat: elementAttr(nameId, 'Format'),
      nameIdIsUsername: elementText(nameId) === username,
      confirmationMethod: elementAttr(confirmation, 'Method'),
      recipient: replaceBases(elementAttr(confirmationData, 'Recipient') || '', flowBases),
      inResponseToMatches: elementAttr(confirmationData, 'InResponseTo') === requestId,
      notOnOrAfterSeconds: deltaSeconds(elementAttr(confirmationData, 'NotOnOrAfter'), assertionIssueInstant),
      conditionsNotBeforeSeconds: deltaSeconds(elementAttr(conditions, 'NotBefore'), assertionIssueInstant),
      conditionsNotOnOrAfterSeconds: deltaSeconds(elementAttr(conditions, 'NotOnOrAfter'), assertionIssueInstant),
      audience: elementText(audience),
      authnContextClassRef: elementText(authnContextRef),
      sessionIndexIsSha256Hex: /^[0-9a-f]{64}$/.test(elementAttr(authnStatement, 'SessionIndex') || ''),
      authnInstantMatchesIssueInstant: elementAttr(authnStatement, 'AuthnInstant') === assertionIssueInstant,
      attributes,
    },
    signature: signatureInfo,
  };
}

function parseSamlMetadata(xml, material, flowBases) {
  const root = parseXml(xml);
  if (!root) return { root: null };
  prepareNamespaces(root);
  const role = firstChild(root, 'IDPSSODescriptor', null) || firstDescendant(root, 'IDPSSODescriptor', null);
  const keyDescriptor = role ? firstChild(role, 'KeyDescriptor', null) : null;
  const certificate = role ? firstDescendant(role, 'X509Certificate', DSIG_NS) : null;
  const subjectCertificate = material.samlCertificateDerBase64;
  const certificateText = elementText(certificate).replace(/\s+/g, '');
  const nameIdFormats = role
    ? childElements(role, 'NameIDFormat', null).map((element) => elementText(element)).sort()
    : [];
  const services = (local) =>
    role
      ? childElements(role, local, null)
          .map((element) => ({ binding: elementAttr(element, 'Binding'), location: replaceBases(elementAttr(element, 'Location') || '', flowBases) }))
          .sort((left, right) => String(left.binding).localeCompare(String(right.binding)))
      : [];
  return {
    root: root.local,
    entityId: replaceBases(elementAttr(root, 'entityID') || '', flowBases),
    wantAuthnRequestsSigned: elementAttr(role, 'WantAuthnRequestsSigned'),
    protocolSupportEnumeration: elementAttr(role, 'protocolSupportEnumeration'),
    keyUse: elementAttr(keyDescriptor, 'use'),
    certificateMatchesFixture: certificateText === subjectCertificate,
    nameIdFormats,
    ssoServices: services('SingleSignOnService'),
    sloServices: services('SingleLogoutService'),
  };
}

function inflateSamlMessage(encoded) {
  const bytes = Buffer.from(encoded, 'base64');
  try {
    return zlib.inflateRawSync(bytes).toString('utf8');
  } catch {
    return zlib.inflateSync(bytes).toString('utf8');
  }
}

function decodeSignedRedirect(location, parameter, material, flowBases, expectedInResponseTo = null) {
  let url;
  try {
    url = new URL(location);
  } catch {
    return { unparsed: true };
  }
  const paramKeys = [...url.searchParams.keys()].sort();
  const rawQuery = String(location).split('?')[1] || '';
  const signatureMarker = '&Signature=';
  const markerIndex = rawQuery.indexOf(signatureMarker);
  let signatureValid = false;
  if (markerIndex >= 0) {
    const signed = rawQuery.slice(0, markerIndex);
    const rawSignature = rawQuery.slice(markerIndex + signatureMarker.length);
    try {
      signatureValid = crypto.verify(
        'RSA-SHA256',
        Buffer.from(signed, 'utf8'),
        material.samlCertPublicKey,
        Buffer.from(decodeURIComponent(rawSignature), 'base64'),
      );
    } catch {
      signatureValid = false;
    }
  }
  let message = null;
  const encoded = url.searchParams.get(parameter);
  if (encoded) {
    try {
      const xml = inflateSamlMessage(encoded);
      const root = parseXml(xml);
      if (root) {
        prepareNamespaces(root);
        const issuer = elementText(firstChild(root, 'Issuer', SAML_ASSERTION_NS));
        const nameId = firstChild(root, 'NameID', SAML_ASSERTION_NS);
        const statusCode = firstDescendant(root, 'StatusCode', SAML_PROTOCOL_NS);
        const issueInstant = elementAttr(root, 'IssueInstant');
        message = {
          root: root.local,
          version: elementAttr(root, 'Version'),
          issuer: replaceBases(issuer, flowBases),
          destination: replaceBases(elementAttr(root, 'Destination') || '', flowBases),
          nameId: nameId ? elementText(nameId) : null,
          nameIdFormat: elementAttr(nameId, 'Format'),
          inResponseToMatches: expectedInResponseTo === null ? null : elementAttr(root, 'InResponseTo') === expectedInResponseTo,
          status: elementAttr(statusCode, 'Value'),
          idFormatValid: /^_.+/.test(elementAttr(root, 'ID') || ''),
          issueInstantFresh: issueInstant ? Math.abs(Date.now() - Date.parse(issueInstant)) < 120000 : false,
        };
      }
    } catch {
      message = null;
    }
  }
  return {
    origin: originLabel(url.origin, flowBases),
    pathname: url.pathname,
    paramKeys,
    sigAlg: url.searchParams.get('SigAlg'),
    relayState: url.searchParams.get('RelayState'),
    signatureValid,
    message,
  };
}

function buildAuthnRequestXml(id, issueInstant, destination, acsUrl, spEntityId) {
  return '<?xml version="1.0" encoding="UTF-8"?>' +
    '<saml2p:AuthnRequest xmlns:saml2p="' + SAML_PROTOCOL_NS + '" xmlns:saml2="' + SAML_ASSERTION_NS + '" ID="' + id + '" Version="2.0" IssueInstant="' + issueInstant + '" Destination="' + destination + '" AssertionConsumerServiceURL="' + acsUrl + '">' +
    '<saml2:Issuer>' + spEntityId + '</saml2:Issuer></saml2p:AuthnRequest>';
}

function buildLogoutRequestXml(id, issueInstant, destination, spEntityId, nameId) {
  return '<?xml version="1.0" encoding="UTF-8"?>' +
    '<saml2p:LogoutRequest xmlns:saml2p="' + SAML_PROTOCOL_NS + '" xmlns:saml2="' + SAML_ASSERTION_NS + '" ID="' + id + '" Version="2.0" IssueInstant="' + issueInstant + '" Destination="' + destination + '">' +
    '<saml2:Issuer>' + spEntityId + '</saml2:Issuer>' +
    '<saml2:NameID Format="' + NAMEID_UNSPECIFIED + '">' + nameId + '</saml2:NameID></saml2p:LogoutRequest>';
}

function buildLogoutResponseXml(id, issueInstant, destination, spEntityId, inResponseTo) {
  const inResponse = inResponseTo ? ' InResponseTo="' + inResponseTo + '"' : '';
  return '<?xml version="1.0" encoding="UTF-8"?>' +
    '<saml2p:LogoutResponse xmlns:saml2p="' + SAML_PROTOCOL_NS + '" xmlns:saml2="' + SAML_ASSERTION_NS + '" ID="' + id + '" Version="2.0" IssueInstant="' + issueInstant + '" Destination="' + destination + '"' + inResponse + '>' +
    '<saml2:Issuer>' + spEntityId + '</saml2:Issuer>' +
    '<saml2p:Status><saml2p:StatusCode Value="' + SAML_SUCCESS + '"/></saml2p:Status></saml2p:LogoutResponse>';
}

// --- minimal RESP client (same shape as the CAS E2E) ---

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

function redisConnectionOptions() {
  return {
    host: process.env.BRAINID_E2E_REDIS_HOST || process.env.SPRING_DATA_REDIS_HOST || 'localhost',
    port: process.env.BRAINID_E2E_REDIS_PORT || process.env.SPRING_DATA_REDIS_PORT || '6379',
    db: process.env.BRAINID_E2E_REDIS_DB || process.env.SPRING_DATA_REDIS_DATABASE || '9',
    password: process.env.BRAINID_E2E_REDIS_PASSWORD || '',
  };
}

async function withRedis(work) {
  const client = await RespConnection.open(redisConnectionOptions());
  try {
    return await work(client);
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
      if (snapshot.has(key)) continue;
      if ((await client.command('TYPE', key)) !== 'string') continue;
      snapshot.set(key, { value: await client.command('GET', key), pttl: await client.command('PTTL', key) });
    }
  }
  return snapshot;
}

async function restoreCounters(client, snapshot) {
  const current = new Set();
  for (const pattern of GUARD_PATTERNS) {
    for (const key of await scanKeys(client, pattern)) current.add(key);
  }
  for (const key of current) {
    if (!snapshot.has(key)) await client.command('DEL', key);
  }
  for (const [key, entry] of snapshot) {
    if (entry.pttl > 0) await client.command('SET', key, entry.value, 'PX', String(entry.pttl));
    else await client.command('SET', key, entry.value);
  }
}

let redisGuardUnavailable = false;

async function withRedisGuard(run) {
  const disabled =
    process.argv.includes('--no-redis-guard') ||
    ['off', 'false', '0'].includes(String(process.env.BRAINID_E2E_REDIS_GUARD || '').toLowerCase());
  if (disabled || redisGuardUnavailable) return run();
  let client;
  try {
    client = await RespConnection.open(redisConnectionOptions());
  } catch (error) {
    redisGuardUnavailable = true;
    console.error('e2e-jwt-flow: Redis guard unavailable (' + error.message + '); login failure/rate-limit counters are not restored.');
    return run();
  }
  let snapshot;
  try {
    snapshot = await snapshotCounters(client);
    if (snapshot.size > 0) await client.command('DEL', ...snapshot.keys());
  } catch (error) {
    client.close();
    redisGuardUnavailable = true;
    console.error('e2e-jwt-flow: Redis guard failed (' + error.message + '); continuing without it');
    return run();
  }
  try {
    return await run();
  } finally {
    try {
      await restoreCounters(client, snapshot);
    } catch (error) {
      console.error('e2e-jwt-flow: restoring Redis counters failed: ' + error.message);
    }
    client.close();
  }
}

function canonical(value) {
  if (Array.isArray(value)) return value.map(canonical);
  if (value && typeof value === 'object') {
    const result = {};
    for (const key of Object.keys(value).sort()) result[key] = canonical(value[key]);
    return result;
  }
  return value;
}

function sameJson(left, right) {
  return JSON.stringify(canonical(left)) === JSON.stringify(canonical(right));
}

function loadFixtureMaterial() {
  const container = process.env.BRAINID_E2E_PG_CONTAINER || 'brainid-local-middleware-postgres-1';
  const user = process.env.BRAINID_E2E_PG_USER || 'brainid';
  const database = process.env.BRAINID_E2E_PG_DB || 'brainid';
  const query = (sql) =>
    execFileSync('docker', ['exec', container, 'psql', '-At', '-U', user, '-d', database, '-c', sql], { encoding: 'utf8' }).trim();
  const jwtPublicKey = query("select public_key from brainid_app_cert where id_ = '" + FIXTURE.jwt.certId + "'");
  const samlCertificate = query("select cert_ from brainid_app_cert where id_ = '" + FIXTURE.saml.certId + "'");
  const spSigningCertificate = query("select sp_signing_certificate from brainid_app_saml_config where id_ = '" + FIXTURE.saml.configId + "'");
  if (!jwtPublicKey.includes('BEGIN PUBLIC KEY') || !samlCertificate.includes('BEGIN CERTIFICATE')) {
    throw new Error('fixture certificates missing; run node rust/scripts/e2e-jwt-seed.mjs first');
  }
  const spKeyFile = process.env.BRAINID_E2E_SAML_SP_KEY || path.join(os.tmpdir(), 'brainid-saml-e2e-sp-key.pem');
  let spPrivateKey;
  try {
    spPrivateKey = crypto.createPrivateKey(fs.readFileSync(spKeyFile, 'utf8'));
  } catch (error) {
    throw new Error('fixture SP private key missing at ' + spKeyFile + '; run node rust/scripts/e2e-jwt-seed.mjs first');
  }
  if (!spSigningCertificate.includes('BEGIN CERTIFICATE')) {
    throw new Error('fixture SP signing certificate missing; run node rust/scripts/e2e-jwt-seed.mjs first');
  }
  const x509 = new crypto.X509Certificate(samlCertificate);
  return {
    jwtPublicKey,
    samlCertificate,
    samlCertPublicKey: x509.publicKey,
    samlCertificateDerBase64: x509.raw.toString('base64'),
    spPrivateKey,
  };
}

async function runFlow(pair, credentials, material) {
  const { role, authBase, ucBase } = pair;
  const bases = { auth: authBase, uc: ucBase };
  const flowBases = { auth: authBase, uc: ucBase, sp: SP_ORIGIN };
  const steps = {};
  const checks = [];
  const observations = {};
  const check = (name, ok, detail) => {
    checks.push(ok ? { name, ok: true } : { name, ok: false, detail: detail || '' });
  };
  const record = (name, step) => {
    steps[name] = step;
    if (process.env.BRAINID_E2E_JWT_DEBUG) {
      console.error('e2e-jwt-flow:', role || 'server', name, 'status=' + step.httpStatus);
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
  const html = { headers: { accept: ACCEPT_HTML } };
  const jar = new CookieJar();

  const loginWith = async (targetJar) => {
    const start = await request(ucBase, targetJar, 'GET', '/oauth2/authorization/uc', html);
    const authorize = start.location ? await request(authBase, targetJar, 'GET', start.location, html) : null;
    const publicSecret = authorize && authorize.httpStatus === 302 ? await request(authBase, targetJar, 'GET', API + '/public_secret?type=login') : null;
    const loginSecret = publicSecret && publicSecret.body && publicSecret.body.result ? publicSecret.body.result.secret : null;
    let login = null;
    let loginContinue = null;
    let grant = null;
    let callback = null;
    let currentUser = null;
    if (typeof loginSecret === 'string') {
      login = await request(authBase, targetJar, 'POST', API + '/login', {
        headers: { 'content-type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({
          username: credentials.username,
          password: encryptPassword(credentials.password, loginSecret),
          'remember-me': 'false',
        }).toString(),
      });
      if (login.body && login.body.success === true) {
        loginContinue = await request(authBase, targetJar, 'GET', API + '/login/continue');
        if (loginContinue.location) {
          grant = await request(authBase, targetJar, 'GET', loginContinue.location, html);
        }
        if (grant && grant.location) {
          callback = await request(ucBase, targetJar, 'GET', grant.location, html);
        }
        if (callback) {
          currentUser = await request(ucBase, targetJar, 'GET', API + '/session/current_user');
        }
      }
    }
    const username = currentUser && currentUser.body && currentUser.body.result ? currentUser.body.result.username : null;
    return { start, authorize, publicSecret, login, loginContinue, grant, callback, currentUser, username };
  };

  const recordLogin = (name, outcome, slotsValue) => {
    record(name, {
      startStatus: outcome.start.httpStatus,
      authorizeStatus: outcome.authorize ? outcome.authorize.httpStatus : null,
      publicSecretStatus: outcome.publicSecret ? outcome.publicSecret.httpStatus : null,
      loginStatus: outcome.login ? outcome.login.httpStatus : null,
      loginContinueStatus: outcome.loginContinue ? outcome.loginContinue.httpStatus : null,
      grantStatus: outcome.grant ? outcome.grant.httpStatus : null,
      callbackStatus: outcome.callback ? outcome.callback.httpStatus : null,
      callbackPath: outcome.callback && outcome.callback.location
        ? normalizeLocation(outcome.callback.location, ucBase, bases).pathname
        : null,
      currentUserStatus: outcome.currentUser ? outcome.currentUser.httpStatus : null,
      authenticatedUser: outcome.username,
      sessionSlots: sessionCookieSlots(slotsValue),
    });
  };

  // ---- JWT anonymous entry points ----
  const jwtAnonHtml = await request(ucBase, new CookieJar(), 'GET', JWT_BASE + '/sso', html);
  record('jwtSsoAnonymousHtml', { httpStatus: jwtAnonHtml.httpStatus, location: normalizeLocation(jwtAnonHtml.location, ucBase, flowBases) });
  check('anonymous browser JWT SSO redirects to the UC login page', jwtAnonHtml.httpStatus === 302 && normalizeLocation(jwtAnonHtml.location, ucBase, flowBases)?.pathname === '/login', 'status=' + jwtAnonHtml.httpStatus);

  const jwtAnonJson = await request(ucBase, new CookieJar(), 'GET', JWT_BASE + '/sso');
  record('jwtSsoAnonymousJson', { httpStatus: jwtAnonJson.httpStatus, body: normalizeBody(jwtAnonJson.body) });
  check('anonymous JSON JWT SSO answers 401', jwtAnonJson.httpStatus === 401, 'status=' + jwtAnonJson.httpStatus);

  // ---- Login (shared UC OIDC client chain) ----
  const login1 = await loginWith(jar);
  recordLogin('loginForJwt', login1, jar.get(SESSION_COOKIE));
  check('UC OIDC login establishes the UC session used by JWT hosting', login1.username === credentials.username && login1.start.httpStatus === 302 && login1.callback && login1.callback.httpStatus === 302, 'user=' + login1.username);
  if (login1.username !== credentials.username) {
    return finish();
  }
  const userId = login1.currentUser.body.result.accountId || login1.currentUser.body.result.id;
  observations.authenticatedUser = login1.username;

  // ---- JWT SSO token ----
  const jwtSso = await request(ucBase, jar, 'GET', withQuery(JWT_BASE + '/sso', { target_url: JWT_TARGET_URL }), html);
  const form = parseHtmlForm(jwtSso.text);
  const token = form.inputs.id_token || null;
  record('jwtSso', {
    httpStatus: jwtSso.httpStatus,
    contentType: jwtSso.contentType,
    formAction: form.action ? replaceBases(form.action, flowBases) : null,
    formMethod: form.method,
    targetUrl: form.inputs.target_url || null,
    hasIdToken: Boolean(token),
    tokenParts: token ? token.split('.').length : 0,
  });
  check('JWT SSO renders the form post page with the configured redirect URL and target', jwtSso.httpStatus === 200 && form.action === FIXTURE.jwt.redirectUrl && form.method === 'POST' && form.inputs.target_url === JWT_TARGET_URL && Boolean(token), 'status=' + jwtSso.httpStatus + ' action=' + form.action + ' method=' + form.method);
  check('JWT SSO token has the three compact JWS parts', token ? token.split('.').length === 3 : false, 'parts=' + (token ? token.split('.').length : 0));

  const jwt = token ? parseJwt(token) : null;
  const jwtHeader = jwt ? jwt.header : null;
  const jwtClaims = jwt ? jwt.claims : null;
  const signatureValid = token ? verifyJwtSignature(token, material.jwtPublicKey) : false;
  record('jwtToken', {
    header: jwtHeader,
    signatureValid,
    claims: jwtClaims ? {
      iss: replaceBases(jwtClaims.iss, flowBases),
      subMatchesCurrentUser: jwtClaims.sub === userId,
      aud: jwtClaims.aud,
      expMinusIat: jwtClaims.exp - jwtClaims.iat,
      iatIsNumber: typeof jwtClaims.iat === 'number',
    } : null,
  });
  check('JWT token header is Nimbus-shaped (alg=RS256 only)', sameJson(jwtHeader, { alg: 'RS256' }), 'header=' + JSON.stringify(jwtHeader));
  check('JWT token signature verifies with the fixture public key', signatureValid, 'signatureValid=' + signatureValid);
  check('JWT token claims match issuer, user-id subject, app-code audience and configured TTL', Boolean(jwtClaims) && replaceBases(jwtClaims.iss, flowBases) === '<uc>' + JWT_BASE + '/sso' && jwtClaims.sub === userId && jwtClaims.aud === FIXTURE.jwt.appCode && jwtClaims.exp - jwtClaims.iat === FIXTURE.jwt.ttlSeconds, 'iss=' + (jwtClaims ? replaceBases(jwtClaims.iss, flowBases) : null) + ' aud=' + (jwtClaims ? jwtClaims.aud : null) + ' ttl=' + (jwtClaims ? jwtClaims.exp - jwtClaims.iat : null));

  const tampered = token ? tamperChecks(token, material.jwtPublicKey) : { genuine: false, claimsTampered: true, signatureTampered: true, algorithmNone: true };
  record('jwtSignatureTamper', tampered);
  check('JWT verification rejects tampered claims, tampered signature and alg=none', tampered.genuine === true && tampered.claimsTampered === false && tampered.signatureTampered === false && tampered.algorithmNone === false, JSON.stringify(tampered));

  let jwtRedis = { uidKeyPresent: false };
  if (token) {
    jwtRedis = await withRedis(async (client) => {
      const cidKey = 'brainid:protocol:jwt:cid_to_authorizations:' + FIXTURE.jwt.clientId;
      const idKeys = await scanKeys(client, 'brainid:protocol:jwt:id_to_authorization:*');
      let authId = null;
      for (const candidate of idKeys) {
        const value = await client.command('GET', candidate);
        if (typeof value === 'string' && value.includes(token)) {
          authId = candidate.slice('brainid:protocol:jwt:id_to_authorization:'.length);
          break;
        }
      }
      // Java's RedisJwtAuthorizationService.save hashes the authorization id for the
      // uid_to_authorizations key (getIdTokenToAuthorization(authorizationId)); mirror it.
      const uidKey = authId ? 'brainid:protocol:jwt:uid_to_authorizations:' + sha256Hex(authId) : null;
      const uidPttl = uidKey ? Number(await client.command('PTTL', uidKey)) : -1;
      const uidValue = uidKey ? await client.command('GET', uidKey) : null;
      const idKey = authId ? 'brainid:protocol:jwt:id_to_authorization:' + authId : null;
      const corrKey = authId ? 'brainid:protocol:jwt:id_to_correlations:' + authId : null;
      const idExists = idKey ? Number(await client.command('EXISTS', idKey)) === 1 : false;
      const idPttl = idKey ? Number(await client.command('PTTL', idKey)) : -1;
      const cidMember = authId ? Number(await client.command('SISMEMBER', cidKey, authId)) === 1 : false;
      const cidPttl = Number(await client.command('PTTL', cidKey));
      const correlations = corrKey ? await client.command('SMEMBERS', corrKey) : [];
      const expected = authId ? [cidKey, idKey, uidKey, corrKey].map((key) => key.slice('brainid:'.length)) : [];
      const correlationMembersMatch = expected.length === 4 && correlations.length === 4 && expected.every((key) => correlations.includes(key));
      const uidMember = uidKey ? uidKey.slice('brainid:'.length) : null;
      const uidInCorrelations = corrKey && uidMember ? Number(await client.command('SISMEMBER', corrKey, uidMember)) === 1 : false;
      const legacyUidKey = authId ? 'protocol:jwt:uid_to_authorizations:' + sha256Hex(authId) : null;
      const idValue = idKey ? await client.command('GET', idKey) : null;
      let recordSummary = null;
      if (typeof idValue === 'string') {
        try {
          const record = JSON.parse(idValue);
          const principal = record && typeof record.principal === 'object' ? record.principal : null;
          const details = principal && typeof principal.details === 'object' ? principal.details : null;
          const user = principal && principal.principal && typeof principal.principal === 'object' ? principal.principal : null;
          recordSummary = {
            topLevelClass: record['@class'] ?? null,
            topLevelKeys: Object.keys(record).sort(),
            principalClass: principal ? principal['@class'] ?? null : null,
            principalAuthenticated: principal ? principal.authenticated === true : false,
            authoritiesWrapperClass: principal && Array.isArray(principal.authorities) ? principal.authorities[0] ?? null : null,
            credentialsNull: principal ? principal.credentials === null : false,
            detailsClass: details ? details['@class'] ?? null : null,
            userClass: user ? user['@class'] ?? null : null,
            userUsername: user ? user.username ?? null : null,
            userAuthoritiesWrapperClass: user && Array.isArray(user.authorities) ? user.authorities[0] ?? null : null,
            legacyPrincipalUsername: principal ? principal.username ?? null : null,
            subject: record.subject ?? null,
            audience: record.audience ?? null,
            clientId: record.clientId ?? null,
            issuedAtIsNumber: typeof record.issuedAt === 'number',
            expiresAtIsNumber: typeof record.expiresAt === 'number',
            ttlBucketSeconds: typeof record.issuedAt === 'number' && typeof record.expiresAt === 'number' ? bucket(Math.round((record.expiresAt - record.issuedAt) * 1000), 5) : null,
            recordIdMatchesKey: authId !== null && record.id === authId,
            tokenMatches: record.token === token,
          };
        } catch {
          recordSummary = { parse: false };
        }
      }

      return {
        uidKeyPresent: typeof uidValue === 'string' && uidValue === token,
        uidTtlBucketSeconds: bucket(uidPttl, 5),
        authorizationFound: Boolean(authId),
        idKeyPresent: idExists,
        idTtlBucketSeconds: bucket(idPttl, 5),
        cidContainsAuthorization: cidMember,
        cidTtlBucketSeconds: bucket(cidPttl, 5),
        correlationMembersMatch,
        uidInCorrelations,
        legacyKeyAbsent: legacyUidKey ? Number(await client.command('EXISTS', legacyUidKey)) === 0 : true,
        record: recordSummary,
      };
    });
  }
  record('jwtAuthorizationRedis', jwtRedis);
  check('JWT authorization is stored under brainid:protocol:jwt keys with the token TTL', jwtRedis.uidKeyPresent === true && jwtRedis.uidTtlBucketSeconds === FIXTURE.jwt.ttlSeconds && jwtRedis.authorizationFound === true && jwtRedis.idKeyPresent === true && jwtRedis.idTtlBucketSeconds === FIXTURE.jwt.ttlSeconds && jwtRedis.cidContainsAuthorization === true && jwtRedis.correlationMembersMatch === true && jwtRedis.uidInCorrelations === true && jwtRedis.legacyKeyAbsent === true, JSON.stringify(jwtRedis));
  check('JWT authorization record is Java-compatible JwtAuthentication JSON with a polymorphic UsernamePasswordAuthenticationToken principal', Boolean(jwtRedis.record) && jwtRedis.record.topLevelClass === 'cn.tolim.brainid.protocol.jwt.JwtAuthentication' && jwtRedis.record.principalClass === 'org.springframework.security.authentication.UsernamePasswordAuthenticationToken' && jwtRedis.record.principalAuthenticated === true && jwtRedis.record.authoritiesWrapperClass === 'java.util.Collections$UnmodifiableRandomAccessList' && jwtRedis.record.credentialsNull === true && jwtRedis.record.detailsClass === 'cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails' && jwtRedis.record.userClass === 'cn.tolim.brainid.support.security.userdetails.UserDetails' && jwtRedis.record.userAuthoritiesWrapperClass === 'java.util.Collections$UnmodifiableSet' && jwtRedis.record.legacyPrincipalUsername === null && jwtRedis.record.subject === userId && jwtRedis.record.audience === FIXTURE.jwt.appCode && jwtRedis.record.clientId === FIXTURE.jwt.clientId && jwtRedis.record.issuedAtIsNumber === true && jwtRedis.record.expiresAtIsNumber === true && jwtRedis.record.ttlBucketSeconds === FIXTURE.jwt.ttlSeconds && jwtRedis.record.recordIdMatchesKey === true && jwtRedis.record.tokenMatches === true, JSON.stringify(jwtRedis.record));


  // ---- JWT SLO ----
  const badSlo = await request(ucBase, jar, 'GET', withQuery(JWT_BASE + '/slo', { post_logout_redirect_uri: 'https://evil.example.test/logout' }));
  record('jwtSloInvalidRedirect', { httpStatus: badSlo.httpStatus, contentType: badSlo.contentType, body: normalizeBody(badSlo.body) });
  check('JWT SLO rejects a post_logout_redirect_uri that differs from the configured one', badSlo.httpStatus === 500 && badSlo.body && badSlo.body.error === 'server_error' && badSlo.body.error_uri === 'https://brainid.tolim.cn', 'status=' + badSlo.httpStatus);

  const jwtSlo = await request(ucBase, jar, 'GET', withQuery(JWT_BASE + '/slo', { post_logout_redirect_uri: FIXTURE.jwt.postLogoutRedirectUri }), html);
  record('jwtSlo', {
    httpStatus: jwtSlo.httpStatus,
    location: normalizeLocation(jwtSlo.location, ucBase, flowBases),
    cookieChanges: jwtSlo.cookieChanges,
    sessionCookieChanged: jwtSlo.sessionCookieChanged,
    sessionCookieSlots: sessionCookieSlots(jar.get(SESSION_COOKIE)),
  });
  check('JWT SLO redirects to the configured post-logout URI and invalidates the UC session', jwtSlo.httpStatus === 302 && jwtSlo.location === FIXTURE.jwt.postLogoutRedirectUri && !sessionCookieSlots(jar.get(SESSION_COOKIE)).includes('uc'), 'status=' + jwtSlo.httpStatus + ' location=' + jwtSlo.location + ' slots=' + JSON.stringify(sessionCookieSlots(jar.get(SESSION_COOKIE))));

  const afterJwtStatus = await request(ucBase, jar, 'GET', API + '/session/current_status');
  record('ucAfterJwtLogoutStatus', { httpStatus: afterJwtStatus.httpStatus, body: normalizeBody(afterJwtStatus.body) });
  check('the UC session is anonymous after JWT SLO', afterJwtStatus.httpStatus === 200 && afterJwtStatus.body && afterJwtStatus.body.result && afterJwtStatus.body.result.authenticated === false, 'status=' + afterJwtStatus.httpStatus);
  const afterJwtUser = await request(ucBase, jar, 'GET', API + '/session/current_user');
  record('ucAfterJwtLogoutCurrentUser', { httpStatus: afterJwtUser.httpStatus, body: normalizeBody(afterJwtUser.body) });
  check('UC current_user is 401 after JWT SLO', afterJwtUser.httpStatus === 401, 'status=' + afterJwtUser.httpStatus);

  const anonSloJar = new CookieJar();
  const anonSlo = await request(ucBase, anonSloJar, 'GET', withQuery(JWT_BASE + '/slo', { post_logout_redirect_uri: FIXTURE.jwt.postLogoutRedirectUri }), html);
  record('jwtSloAnonymous', { httpStatus: anonSlo.httpStatus, location: normalizeLocation(anonSlo.location, ucBase, flowBases) });
  check('anonymous JWT SLO with the configured redirect URI still redirects', anonSlo.httpStatus === 302 && anonSlo.location === FIXTURE.jwt.postLogoutRedirectUri, 'status=' + anonSlo.httpStatus);

  // ---- SAML metadata and anonymous SSO ----
  const metadataResponse = await request(ucBase, new CookieJar(), 'GET', SAML_BASE + '/metadata');
  const metadata = parseSamlMetadata(metadataResponse.text, material, flowBases);
  record('samlMetadata', { httpStatus: metadataResponse.httpStatus, contentType: metadataResponse.contentType, metadata });
  check('SAML metadata exposes the entity, signing key, NameID formats and bindings', metadataResponse.httpStatus === 200 && metadata.entityId === '<uc>' + SAML_BASE && metadata.wantAuthnRequestsSigned === 'false' && metadata.protocolSupportEnumeration === SAML_PROTOCOL_NS && metadata.keyUse === 'signing' && metadata.certificateMatchesFixture === true && metadata.nameIdFormats.length === 3 && metadata.ssoServices.length === 2 && metadata.sloServices.length === 2, 'status=' + metadataResponse.httpStatus);

  const samlAnonHtml = await request(ucBase, new CookieJar(), 'GET', SAML_BASE + '/sso', html);
  record('samlSsoAnonymousHtml', { httpStatus: samlAnonHtml.httpStatus, location: normalizeLocation(samlAnonHtml.location, ucBase, flowBases) });
  check('anonymous browser SAML SSO redirects to the UC login page', samlAnonHtml.httpStatus === 302 && normalizeLocation(samlAnonHtml.location, ucBase, flowBases)?.pathname === '/login', 'status=' + samlAnonHtml.httpStatus);
  const samlAnonJson = await request(ucBase, new CookieJar(), 'GET', SAML_BASE + '/sso');
  record('samlSsoAnonymousJson', { httpStatus: samlAnonJson.httpStatus, body: normalizeBody(samlAnonJson.body) });
  check('anonymous JSON SAML SSO answers 401', samlAnonJson.httpStatus === 401, 'status=' + samlAnonJson.httpStatus);

  // ---- Login again for SAML ----
  const samlJar = new CookieJar();
  const login2 = await loginWith(samlJar);
  recordLogin('loginForSaml', login2, samlJar.get(SESSION_COOKIE));
  check('UC OIDC login establishes the UC session used by SAML hosting', login2.username === credentials.username, 'user=' + login2.username);
  if (login2.username !== credentials.username) return finish();

  // ---- SAML AuthnRequest SSO ----
  const authnRequestId = '_e2e_authn_' + crypto.randomUUID();
  const authnXml = buildAuthnRequestXml(
    authnRequestId,
    new Date().toISOString(),
    ucBase + SAML_BASE + '/sso',
    FIXTURE.saml.acsUrl,
    FIXTURE.saml.spEntityId,
  );
  const encodedAuthn = zlib.deflateRawSync(Buffer.from(authnXml)).toString('base64');
  const relayState = 'from-e2e-relay';
  const samlSso = await request(ucBase, samlJar, 'GET', withQuery(SAML_BASE + '/sso', { SAMLRequest: encodedAuthn, RelayState: relayState }), html);
  const samlForm = parseHtmlForm(samlSso.text);
  record('samlSso', {
    httpStatus: samlSso.httpStatus,
    contentType: samlSso.contentType,
    formAction: samlForm.action,
    formMethod: samlForm.method,
    relayState: samlForm.inputs.RelayState || null,
    hasSamlResponse: Boolean(samlForm.inputs.SAMLResponse),
  });
  check('SAML AuthnRequest SSO renders the POST form to the ACS URL and echoes RelayState', samlSso.httpStatus === 200 && samlForm.action === FIXTURE.saml.acsUrl && String(samlForm.method).toLowerCase() === 'post' && samlForm.inputs.RelayState === relayState && Boolean(samlForm.inputs.SAMLResponse), 'status=' + samlSso.httpStatus + ' action=' + samlForm.action + ' method=' + samlForm.method);

  const samlXml = samlForm.inputs.SAMLResponse ? Buffer.from(samlForm.inputs.SAMLResponse, 'base64').toString('utf8') : '';
  const samlResponse = samlXml ? parseSamlResponse(samlXml, authnRequestId, material, flowBases, credentials.username, userId) : { root: null };
  record('samlResponse', samlResponse);
  check('SAML response is a signed success assertion with the configured TTL and user claims', samlResponse.root === 'Response' && samlResponse.version === '2.0' && samlResponse.destination === '<sp>/saml/acs' && samlResponse.inResponseToMatches === true && samlResponse.status === SAML_SUCCESS && samlResponse.hasEncryptedAssertion === false && Boolean(samlResponse.assertion) && samlResponse.assertion.nameIdIsUsername === true && samlResponse.assertion.nameIdFormat === NAMEID_UNSPECIFIED && samlResponse.assertion.recipient === '<sp>/saml/acs' && samlResponse.assertion.inResponseToMatches === true && samlResponse.assertion.notOnOrAfterSeconds === FIXTURE.saml.ttlSeconds && samlResponse.assertion.conditionsNotBeforeSeconds === -30 && samlResponse.assertion.conditionsNotOnOrAfterSeconds === FIXTURE.saml.ttlSeconds && samlResponse.assertion.audience === FIXTURE.saml.spEntityId && samlResponse.assertion.sessionIndexIsSha256Hex === true && samlResponse.assertion.attributes.userId === '<user-id>' && samlResponse.assertion.attributes.username === '<username>', 'root=' + samlResponse.root + ' ttl=' + (samlResponse.assertion ? samlResponse.assertion.notOnOrAfterSeconds : null));
  check('SAML assertion signature and digest verify with the fixture certificate', Boolean(samlResponse.signature) && samlResponse.signature.present === true && samlResponse.signature.signatureValid === true && samlResponse.signature.digestValid === true && samlResponse.signature.certificateMatches === true && samlResponse.signature.covered === 'assertion' && samlResponse.signature.signatureMethod === RSA_SHA256_URI, JSON.stringify(samlResponse.signature));

  const replayAuthn = await request(ucBase, samlJar, 'GET', withQuery(SAML_BASE + '/sso', { SAMLRequest: encodedAuthn }), html);
  record('samlAuthnReplay', { httpStatus: replayAuthn.httpStatus });
  check('a replayed SAML AuthnRequest is rejected with 400', replayAuthn.httpStatus === 400, 'status=' + replayAuthn.httpStatus);

  const replayRedis = await withRedis(async (client) => {
    const key = 'brainid:protocol:saml:replay:' + sha256Hex(FIXTURE.saml.appId + ':' + authnRequestId);
    const pttl = Number(await client.command('PTTL', key));
    const legacyKey = 'protocol:saml:replay:' + sha256Hex(FIXTURE.saml.appId + ':' + authnRequestId);
    return {
      present: pttl > 0,
      ttlBucketSeconds: bucket(pttl, 5),
      legacyKeyAbsent: Number(await client.command('EXISTS', legacyKey)) === 0,
    };
  });
  record('samlReplayCache', replayRedis);
  check('SAML replay cache uses brainid:protocol:saml:replay with a 5 minute TTL', replayRedis.present === true && replayRedis.ttlBucketSeconds === 300 && replayRedis.legacyKeyAbsent === true, JSON.stringify(replayRedis));

  // ---- SAML SLO: wrong NameID is rejected without logout ----
  const wrongLogoutId = '_e2e_logout_bad_' + crypto.randomUUID();
  const wrongLogoutXml = buildLogoutRequestXml(wrongLogoutId, new Date().toISOString(), ucBase + SAML_BASE + '/slo', FIXTURE.saml.spEntityId, 'not-the-user');
  const wrongLogoutQuery = signedSamlQuery('SAMLRequest', wrongLogoutXml, null, material);
  const badNameId = await request(ucBase, samlJar, 'GET', SAML_BASE + '/slo?' + wrongLogoutQuery, html);
  record('samlSloInvalidNameId', { httpStatus: badNameId.httpStatus });
  check('SAML SLO with a different NameID is rejected with 400', badNameId.httpStatus === 400, 'status=' + badNameId.httpStatus);
  const stillAuth = await request(ucBase, samlJar, 'GET', API + '/session/current_status');
  record('ucStillAuthenticatedAfterRejectedSlo', { httpStatus: stillAuth.httpStatus, body: normalizeBody(stillAuth.body) });
  check('a rejected SAML SLO leaves the session authenticated', stillAuth.body && stillAuth.body.result && stillAuth.body.result.authenticated === true, 'authenticated=' + (stillAuth.body && stillAuth.body.result ? stillAuth.body.result.authenticated : null));

  // ---- SAML SLO init (IdP-initiated logout) ----
  const sloInit = await request(ucBase, samlJar, 'GET', SAML_BASE + '/slo/init', html);
  const sloInitDecoded = sloInit.location ? decodeSignedRedirect(sloInit.location, 'SAMLRequest', material, flowBases) : null;
  record('samlSloInit', {
    httpStatus: sloInit.httpStatus,
    redirect: sloInitDecoded,
    cookieChanges: sloInit.cookieChanges,
    sessionCookieChanged: sloInit.sessionCookieChanged,
    sessionCookieSlots: sessionCookieSlots(samlJar.get(SESSION_COOKIE)),
  });
  check('SAML SLO init builds a signed LogoutRequest redirect and invalidates the UC session', sloInit.httpStatus === 302 && sloInitDecoded && sloInitDecoded.origin === '<sp>' && sloInitDecoded.pathname === '/saml/slo' && sloInitDecoded.sigAlg === RSA_SHA256_URI && sloInitDecoded.signatureValid === true && sloInitDecoded.message && sloInitDecoded.message.root === 'LogoutRequest' && sloInitDecoded.message.destination === '<sp>/saml/slo' && sloInitDecoded.message.issuer === '<uc>' + SAML_BASE && sloInitDecoded.message.nameId === credentials.username && sloInitDecoded.message.nameIdFormat === NAMEID_UNSPECIFIED && sloInitDecoded.message.idFormatValid === true && sloInitDecoded.message.issueInstantFresh === true && !sessionCookieSlots(samlJar.get(SESSION_COOKIE)).includes('uc'), 'status=' + sloInit.httpStatus + ' slots=' + JSON.stringify(sessionCookieSlots(samlJar.get(SESSION_COOKIE))));

  const afterSloInitStatus = await request(ucBase, samlJar, 'GET', API + '/session/current_status');
  record('ucAfterSamlSloInitStatus', { httpStatus: afterSloInitStatus.httpStatus, body: normalizeBody(afterSloInitStatus.body) });
  check('the UC session is anonymous after SAML SLO init', afterSloInitStatus.body && afterSloInitStatus.body.result && afterSloInitStatus.body.result.authenticated === false, 'authenticated=' + (afterSloInitStatus.body && afterSloInitStatus.body.result ? afterSloInitStatus.body.result.authenticated : null));

  // ---- SAML SLO request (SP-initiated) ----
  const logoutId = '_e2e_logout_' + crypto.randomUUID();
  const logoutXml = buildLogoutRequestXml(logoutId, new Date().toISOString(), ucBase + SAML_BASE + '/slo', FIXTURE.saml.spEntityId, credentials.username);
  const logoutQuery = signedSamlQuery('SAMLRequest', logoutXml, 'slo-relay', material);
  const sloRequest = await request(ucBase, new CookieJar(), 'GET', SAML_BASE + '/slo?' + logoutQuery, html);
  const sloResponseDecoded = sloRequest.location ? decodeSignedRedirect(sloRequest.location, 'SAMLResponse', material, flowBases, logoutId) : null;
  record('samlSloRequest', {
    httpStatus: sloRequest.httpStatus,
    redirect: sloResponseDecoded,
  });
  check('a SAML LogoutRequest is answered with a signed LogoutResponse redirect', sloRequest.httpStatus === 302 && sloRequest.location && sloResponseDecoded && sloResponseDecoded.origin === '<sp>' && sloResponseDecoded.pathname === '/saml/slo' && sloResponseDecoded.relayState === 'slo-relay' && sloResponseDecoded.sigAlg === RSA_SHA256_URI && sloResponseDecoded.signatureValid === true && sloResponseDecoded.message && sloResponseDecoded.message.root === 'LogoutResponse' && sloResponseDecoded.message.inResponseToMatches === true && sloResponseDecoded.message.destination === '<sp>/saml/slo' && sloResponseDecoded.message.status === SAML_SUCCESS, 'status=' + sloRequest.httpStatus);

  const replayLogout = await request(ucBase, new CookieJar(), 'GET', SAML_BASE + '/slo?' + logoutQuery, html);
  record('samlLogoutReplay', { httpStatus: replayLogout.httpStatus });
  check('a replayed SAML LogoutRequest is rejected with 400', replayLogout.httpStatus === 400, 'status=' + replayLogout.httpStatus);

  // ---- SAML LogoutResponse handling (SP-sent response, issuer = SP entity) ----
  const spLogoutResponseId = '_e2e_logout_resp_' + crypto.randomUUID();
  const spLogoutResponseXml = buildLogoutResponseXml(
    spLogoutResponseId,
    new Date().toISOString(),
    FIXTURE.saml.sloUrl,
    FIXTURE.saml.spEntityId,
    logoutId,
  );
  const encodedLogoutResponse = zlib.deflateRawSync(Buffer.from(spLogoutResponseXml)).toString('base64');
  const sloResponseHandled = await request(ucBase, new CookieJar(), 'GET', withQuery(SAML_BASE + '/slo', { SAMLResponse: encodedLogoutResponse, RelayState: 'slo-relay' }), html);
  record('samlSloResponseHandled', {
    httpStatus: sloResponseHandled.httpStatus,
    location: normalizeLocation(sloResponseHandled.location, ucBase, flowBases),
  });
  check('a SAML LogoutResponse redirects to the UC login page', sloResponseHandled.httpStatus === 302 && normalizeLocation(sloResponseHandled.location, ucBase, flowBases)?.pathname === '/login', 'status=' + sloResponseHandled.httpStatus);

  observations.samlNameId = credentials.username;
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
  const material = loadFixtureMaterial();
  const outcomes = await withRedisGuard(async () => {
    const results = [];
    for (const pair of pairs) {
      results.push(await runFlow(pair, credentials, material));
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
  for (const step of new Set([...Object.keys(java.steps), ...Object.keys(rust.steps)])) {
    if (!sameJson(java.steps[step], rust.steps[step])) {
      diffs.push({ step, java: java.steps[step] ?? null, rust: rust.steps[step] ?? null });
    }
  }
  const match = diffs.length === 0 && java.passed && rust.passed;
  console.log(JSON.stringify({
    match,
    comparedSteps: Object.keys(java.steps).filter((step) => step in rust.steps),
    baseUrls: {
      java: { auth: java.baseUrls.auth, uc: java.baseUrls.uc },
      rust: { auth: rust.baseUrls.auth, uc: rust.baseUrls.uc },
    },
    observations: { java: java.observations, rust: rust.observations },
    checks: { java: java.checks, rust: rust.checks },
    diffs,
  }, null, 2));
  process.exitCode = match ? 0 : 1;
}

main().catch((error) => {
  console.error('e2e-jwt-flow: ' + (error && error.stack ? error.stack : error));
  process.exit(1);
});
