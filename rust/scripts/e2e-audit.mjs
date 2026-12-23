#!/usr/bin/env node
import { execFileSync } from 'node:child_process';
import { isDeepStrictEqual } from 'node:util';
import { fileURLToPath } from 'node:url';

const API = '/apis/brainid.tolim.cn/v1';
const SEED_SCRIPT = fileURLToPath(new URL('../record/mgt-repo/seed-admin-session.py', import.meta.url));
const ELASTICSEARCH = (process.env.BRAINID_ELASTICSEARCH_URL || 'http://localhost:9200').replace(/\/$/, '');
const PG_CONTAINER = process.env.BRAINID_E2E_PG_CONTAINER || 'brainid-local-middleware-postgres-1';
const DEBUG = Boolean(process.env.BRAINID_E2E_AUDIT_DEBUG);
const SESSION_COOKIE = '__Secure-Session-Cookie-44wiygwj=v1.bWd0PTNhMjMxYTE0LTAzNjUtNDI1MS1iMjNmLTczYjFiYWU3YzE3Mg';
const CSRF_TOKEN = 'audit-e2e-csrf-token';
const MUTATION_PATH = `${API}/authn/mfa/config`;
const MUTATION_BODY = { enabledMethods: ['SMS', 'EMAIL', 'OTP'] };
const EVENT_TYPE = 'brainid:event:save_mfa_configuration';

function usage() {
  return [
    'Usage: node rust/scripts/e2e-audit.mjs <java-mgt-url> <rust-mgt-url>',
    '',
    'Prerequisites: PostgreSQL/Redis/Elasticsearch from the local middleware, the Java mgt',
    'bootJar and the Rust brainid-mgt binary. The script seeds the shared admin session,',
    'saves the MFA configuration through each server, then compares the ES audit document,',
    'the brainid_audit SQL row, and the mgt /audit/list response.',
  ].join('\n');
}

function seedSession() {
  execFileSync('python3', [SEED_SCRIPT], { stdio: ['ignore', 'ignore', 'inherit'] });
}

function auditHeaders() {
  return {
    Cookie: `${SESSION_COOKIE}; __Host-Csrf-Cookie-9gw1t3s3=${CSRF_TOKEN}`,
    'brainid-csrf': CSRF_TOKEN,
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
        // Keep non-JSON results as text.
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

function assertEqual(label, left, right) {
  if (!isDeepStrictEqual(left, right)) {
    console.error(`MISMATCH ${label}`);
    console.error('java:', JSON.stringify(left, null, 2));
    console.error('rust:', JSON.stringify(right, null, 2));
    throw new Error(`${label} differs between Java and Rust`);
  }
  return true;
}


function stabilizeTargetIds(source) {
  const copy = JSON.parse(JSON.stringify(source));
  if (Array.isArray(copy.targets)) {
    for (const target of copy.targets) {
      if (!target.id) {
        throw new Error('audit target has an empty id');
      }
      target.id = '<target-id>';
    }
  }
  return copy;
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

async function runBrowserUserAgentScenario(javaUrl, rustUrl) {
  const outcomes = {};
  for (const [label, url] of [['java', javaUrl], ['rust', rustUrl]]) {
    const mutation = await request(url, 'PUT', MUTATION_PATH, {
      body: MUTATION_BODY,
      headers: { 'User-Agent': CHROME_UA },
    });
    if (mutation.httpStatus !== 200 || !mutation.body || mutation.body.requestId === undefined) {
      throw new Error(`${label} browser mutation failed: status=${mutation.httpStatus} body=${mutation.text.slice(0, 400)}`);
    }
    const hit = await findAuditDocument(mutation.body.requestId);
    outcomes[label] = normalizeSource(hit._source);
  }
  assertEqual('browser user-agent audit document', outcomes.java, outcomes.rust);
  const expectedAgent = {
    device_type: 'Desktop',
    platform: 'Win10',
    platform_version: '10.0',
    browser: 'Chrome',
    browser_type: 'Browser',
    browser_major_version: '120',
  };
  assertEqual('browser user-agent parsed fields', outcomes.java.user_agent, expectedAgent);
  return 2;
}

async function runFailureScenarios(javaUrl, rustUrl) {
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
    const outcomes = {};
    for (const [label, url] of [['java', javaUrl], ['rust', rustUrl]]) {
      const response = await request(url, scenario.method, scenario.path, { body: scenario.body });
      if (!response.requestId) {
        throw new Error(`${label} ${scenario.name}: no requestId header`);
      }
      const hit = await findAuditDocument(response.requestId);
      const source = normalizeFailureSource(hit._source);
      if (!source.event || source.event.status !== 'fail') {
        throw new Error(`${label} ${scenario.name}: audit event is not a failure: ${JSON.stringify(source.event)}`);
      }
      if (source.event.type !== scenario.eventType) {
        throw new Error(`${label} ${scenario.name}: event type ${source.event.type} != ${scenario.eventType}`);
      }
      if (source.event.result && typeof source.event.result === 'object') {
        if (!source.event.result.summary || !source.event.result.httpStatus) {
          throw new Error(`${label} ${scenario.name}: exception result is missing summary/httpStatus`);
        }
      } else {
        throw new Error(`${label} ${scenario.name}: failure result is not a serialized exception: ${JSON.stringify(source.event.result)}`);
      }
      const sqlRow = readSqlRow(response.requestId);
      if (sqlRow && sqlRow !== null) {
        compareSqlRow(sqlRow, hit, label);
      }
      outcomes[label] = source;
    }
    assertEqual(`failure audit document: ${scenario.name}`, outcomes.java, outcomes.rust);
    checks += 1;
  }
  return checks;
}

async function runPolicyScenario(javaUrl, rustUrl) {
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
  const outcomes = {};
  for (const [label, url] of [['java', javaUrl], ['rust', rustUrl]]) {
    const created = await request(url, 'POST', createPath, { body });
    if (created.httpStatus !== 200 || !created.body || created.body.success !== true || typeof created.body.result !== 'string') {
      throw new Error(`${label} policy creation failed: status=${created.httpStatus} body=${created.text.slice(0, 400)}`);
    }
    const id = created.body.result;
    const hit = await findAuditDocument(created.body.requestId);
    const source = normalizeSource(hit._source);
    if (source.event && source.event.result && typeof source.event.result === 'object' && source.event.result.result === id) {
      source.event.result.result = '<policy-id>';
    }
    outcomes[label] = { id, source };
    if (!source.targets || source.targets.length !== 1 || source.targets[0].id !== id || source.targets[0].name !== name || source.targets[0].type !== 'authentication_policy') {
      throw new Error(`${label} policy audit targets are wrong: ${JSON.stringify(source.targets)}`);
    }
  }
  assertEqual('policy audit document source (targets normalized)', stabilizeTargetIds(outcomes.java.source), stabilizeTargetIds(outcomes.rust.source));
  let checks = 1;
  for (const [label, url] of [['java', javaUrl], ['rust', rustUrl]]) {
    const deleted = await request(url, 'DELETE', `${API}/authn/authentication_policy/delete/${outcomes[label].id}`);
    if (deleted.httpStatus !== 200 || !deleted.body || deleted.body.success !== true) {
      throw new Error(`${label} policy cleanup failed: status=${deleted.httpStatus} body=${deleted.text.slice(0, 400)}`);
    }
    checks += 1;
  }
  return { checks, name, javaId: outcomes.java.id, rustId: outcomes.rust.id, targets: outcomes.java.source.targets };
}

async function main() {
  const args = process.argv.slice(2);
  if (args.length !== 2) {
    console.error(usage());
    process.exit(2);
  }
  const [javaUrl, rustUrl] = args;
  seedSession();
  console.log('Seeded shared mgt admin session.');
  console.log('Running Java:', javaUrl);
  const java = await runServer(javaUrl, 'java');
  console.log('Running Rust:', rustUrl);
  const rust = await runServer(rustUrl, 'rust');
  await es('/brainid-audit-*/_refresh', { method: 'POST' });
  const listPath = `${API}/audit/list?userType=admin&eventType=${encodeURIComponent(EVENT_TYPE)}&pageSize=50`;
  const javaListResponse = await request(javaUrl, 'GET', listPath);
  const rustListResponse = await request(rustUrl, 'GET', listPath);
  java.normalizedList = normalizeListResponse(javaListResponse);
  rust.normalizedList = normalizeListResponse(rustListResponse);
  java.listIds = ((javaListResponse.body.result && javaListResponse.body.result.list) || []).map((item) => item.id);
  rust.listIds = ((rustListResponse.body.result && rustListResponse.body.result.list) || []).map((item) => item.id);
  let checks = 0;
  const normalizeMutationResponse = (body) => {
    const copy = JSON.parse(JSON.stringify(body || {}));
    delete copy.requestId;
    return stripNulls(copy);
  };
  assertEqual('mutation response', normalizeMutationResponse(java.mutation.body), normalizeMutationResponse(rust.mutation.body));
  checks += 1;
  assertEqual('audit document identity', { actor: java.normalizedSource.actor?.id, event: java.normalizedSource.event?.type }, { actor: rust.normalizedSource.actor?.id, event: rust.normalizedSource.event?.type });
  checks += 1;
  assertEqual('audit document source', java.normalizedSource, rust.normalizedSource);
  checks += 1;
  assertEqual('audit list response', java.normalizedList, rust.normalizedList);
  checks += 1;
  if (!java.listIds.includes(java.hit._id) || !rust.listIds.includes(rust.hit._id)) {
    throw new Error('audit list does not contain the newly indexed document');
  }
  checks += 1;
  const policy = await runPolicyScenario(javaUrl, rustUrl);
  checks += policy.checks;
  const browserChecks = await runBrowserUserAgentScenario(javaUrl, rustUrl);
  checks += browserChecks;
  const failureChecks = await runFailureScenarios(javaUrl, rustUrl);
  checks += failureChecks;
  const summary = {
    match: true,
    checks,
    policyScenario: policy,
    browserUserAgentChecks: browserChecks,
    failureChecks,
    java: {
      requestId: java.requestId,
      auditId: java.hit._id,
      event: java.normalizedSource.event,
      actor: java.normalizedSource.actor,
      userAgent: java.normalizedSource.user_agent,
      geoLocation: java.normalizedSource.geo_location,
      listTotal: java.normalizedList.result?.pagination?.total,
    },
    rust: {
      requestId: rust.requestId,
      auditId: rust.hit._id,
      event: rust.normalizedSource.event,
      actor: rust.normalizedSource.actor,
      userAgent: rust.normalizedSource.user_agent,
      geoLocation: rust.normalizedSource.geo_location,
      listTotal: rust.normalizedList.result?.pagination?.total,
    },
  };
  console.log(JSON.stringify(summary, null, 2));
  if (DEBUG) {
    console.log('java normalized source:', JSON.stringify(java.normalizedSource, null, 2));
    console.log('rust normalized source:', JSON.stringify(rust.normalizedSource, null, 2));
  }
}

main().catch((error) => {
  console.error(error && error.stack ? error.stack : error);
  process.exit(1);
});