#!/usr/bin/env node
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { FIXTURE as F } from './e2e-openapi-fixture.mjs';

const API = '/apis/brainid.tolim.cn/v1';
const SEED_SCRIPT = fileURLToPath(new URL('./e2e-openapi-seed.mjs', import.meta.url));
const DEBUG = Boolean(process.env.BRAINID_E2E_OPENAPI_DEBUG);
const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const TIMESTAMP_PATTERN = /^\d{4}-\d{2}-\d{2}[T ]\d{2}:\d{2}:\d{2}(\.\d+)?$/;

function usage() {
  return [
    'Usage: node rust/scripts/e2e-openapi-flow.mjs <base-url>',
    '       node rust/scripts/e2e-openapi-flow.mjs <java-base-url> <rust-base-url>',
    '',
    'Prerequisites: local PostgreSQL/Redis containers,',
    '  node rust/scripts/e2e-openapi-seed.mjs            (run by this script before every server run)',
    '  node rust/scripts/e2e-openapi-seed.mjs --cleanup  (run after the comparison)',
  ].join('\n');
}

function resetFixture() {
  execFileSync(process.execPath, [SEED_SCRIPT], { stdio: ['ignore', 'ignore', 'inherit'] });
}

async function request(baseUrl, method, path, options = {}) {
  const headers = { accept: 'application/json', ...(options.headers || {}) };
  if (options.token) {
    headers['x-brainid-access-token'] = options.token;
  }
  const hasContentType = Object.keys(headers).some((name) => name.toLowerCase() === 'content-type');
  if (options.body !== undefined && !hasContentType) {
    headers['content-type'] = 'application/json';
  }
  let response;
  try {
    response = await fetch(new URL(path, baseUrl), {
      method,
      headers,
      body:
        options.rawBody !== undefined
          ? options.rawBody
          : options.body === undefined
            ? undefined
            : JSON.stringify(options.body),
      redirect: 'manual',
    });
  } catch (error) {
    const cause = error && error.cause && error.cause.message ? ' (' + error.cause.message + ')' : '';
    throw new Error('request failed: ' + method + ' ' + path.split('?')[0] + ': ' + (error.message || error) + cause);
  }
  const text = await response.text();
  let body = null;
  try {
    body = JSON.parse(text);
  } catch {
    body = null;
  }
  return { httpStatus: response.status, body, text };
}

function scrub(value) {
  if (Array.isArray(value)) {
    return value.map(scrub);
  }
  if (value && typeof value === 'object') {
    const result = {};
    for (const key of Object.keys(value)) {
      if (key === 'requestId') {
        continue;
      }
      if (key === 'access_token' && typeof value[key] === 'string' && value[key].length > 0) {
        result[key] = '<access_token>';
      } else {
        result[key] = scrub(value[key]);
      }
    }
    if (Array.isArray(result.list)) {
      result.list = [...result.list].sort((left, right) =>
        String(left && left.id !== undefined ? left.id : '').localeCompare(
          String(right && right.id !== undefined ? right.id : ''),
        ),
      );
    }
    return result;
  }
  if (typeof value === 'string') {
    if (UUID_PATTERN.test(value)) {
      return '<uuid>';
    }
    if (TIMESTAMP_PATTERN.test(value)) {
      return '<timestamp>';
    }
  }
  return value;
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

function responseStep(response) {
  return { httpStatus: response.httpStatus, body: scrub(response.body) };
}

function listedIds(response) {
  return ((response.body && response.body.result && response.body.result.list) || [])
    .map((entry) => entry.id)
    .sort();
}

async function runFlow(baseUrl) {
  const steps = {};
  const checks = [];
  const observations = {};
  const check = (name, ok, detail) => {
    checks.push(ok ? { name, ok: true } : { name, ok: false, detail: detail === undefined ? undefined : String(detail) });
  };
  const record = (name, step) => {
    steps[name] = step;
    if (DEBUG) {
      console.error('e2e-openapi:', baseUrl, name, step.httpStatus === undefined ? '' : 'status=' + step.httpStatus);
    }
  };
  const recordResponse = (name, response) => {
    record(name, responseStep(response));
    return response;
  };
  const describe = (response) => 'status=' + response.httpStatus + ' body=' + JSON.stringify(response.body);
  const expectCode = (name, response, code) => {
    check(name, response.httpStatus === 200 && response.body !== null && response.body.code === code, describe(response));
  };
  const get = (path) => request(baseUrl, 'GET', API + path, { token });
  const send = (method, path, body) => request(baseUrl, method, API + path, { token, body });
  let token = null;

  resetFixture();

  const tokenResponse = await request(baseUrl, 'POST', API + '/auth/access_token', {
    body: { client_id: F.clientId, client_secret: F.clientSecret },
  });
  token = typeof tokenResponse.body?.access_token === 'string' ? tokenResponse.body.access_token : null;
  const tokenShapeOk = Boolean(token) && token.length === 128 && /^[A-Za-z0-9_-]+$/.test(token);
  observations.accessTokenLength = token ? token.length : 0;
  record('access-token-issue', responseStep(tokenResponse));
  check(
    'access_token issues a 128-character URL-safe token with code 0 and expires_in 7200',
    tokenResponse.httpStatus === 200 && tokenShapeOk && tokenResponse.body?.code === '0' && tokenResponse.body?.expires_in === 7200,
    describe(tokenResponse),
  );

  const reuseResponse = await request(baseUrl, 'POST', API + '/auth/access_token', {
    body: { client_id: F.clientId, client_secret: F.clientSecret },
  });
  const reused = token !== null && reuseResponse.body?.access_token === token;
  const remaining = reuseResponse.body?.expires_in;
  const remainingOk = Number.isInteger(remaining) && remaining > 0 && remaining <= 7200;
  observations.tokenReused = reused;
  record('access-token-reuse', {
    httpStatus: reuseResponse.httpStatus,
    body: {
      access_token: reused ? '<access_token>' : reuseResponse.body?.access_token ?? null,
      expires_in: remainingOk ? '<remaining>' : remaining ?? null,
      code: reuseResponse.body?.code ?? null,
      msg: reuseResponse.body?.msg ?? null,
    },
  });
  check(
    'a second access_token request returns the cached token with a positive remaining lifetime',
    reuseResponse.httpStatus === 200 && reused && remainingOk,
    describe(reuseResponse),
  );

  for (const [name, payload, code, label] of [
    ['access-token-wrong-secret', { client_id: F.clientId, client_secret: 'rt_openapi_e2e_wrong_secret' }, '10003', 'access_token rejects a wrong client_secret with 10003'],
    ['access-token-unknown-client', { client_id: 'rt_openapi_e2e_unknown_client', client_secret: F.clientSecret }, '10003', 'access_token rejects an unknown client_id with 10003'],
    ['access-token-blank-client-id', { client_id: '   ', client_secret: F.clientSecret }, '10003', 'access_token rejects a blank client_id with 10003'],
    ['access-token-blank-secret', { client_id: F.clientId, client_secret: '' }, '10003', 'access_token rejects a blank client_secret with 10003'],
    ['access-token-empty-body', {}, '10003', 'access_token answers 10003 for an empty JSON object'],
    ['access-token-disabled-app', { client_id: F.disabledClientId, client_secret: F.disabledClientSecret }, '10004', 'access_token answers client_unauthorized (10004) for a disabled application'],
  ]) {
    const response = recordResponse(name, await request(baseUrl, 'POST', API + '/auth/access_token', { body: payload }));
    expectCode(label, response, code);
  }

  const readonlyTokenResponse = await request(baseUrl, 'POST', API + '/auth/access_token', {
    body: { client_id: F.readonlyClientId, client_secret: F.readonlyClientSecret },
  });
  const readonlyToken = typeof readonlyTokenResponse.body?.access_token === 'string' ? readonlyTokenResponse.body.access_token : null;
  record('access-token-readonly-app', responseStep(readonlyTokenResponse));
  check(
    'the read-only application also receives a 128-character access token',
    readonlyTokenResponse.httpStatus === 200 && readonlyTokenResponse.body?.code === '0' && typeof readonlyToken === 'string' && readonlyToken.length === 128,
    describe(readonlyTokenResponse),
  );

  const noOrgTokenResponse = await request(baseUrl, 'POST', API + '/auth/access_token', {
    body: { client_id: F.noOrgClientId, client_secret: F.noOrgClientSecret },
  });
  const noOrgToken = typeof noOrgTokenResponse.body?.access_token === 'string' ? noOrgTokenResponse.body.access_token : null;
  record('access-token-no-org-app', responseStep(noOrgTokenResponse));
  check(
    'the no-organization application receives an access token',
    noOrgTokenResponse.httpStatus === 200 && noOrgTokenResponse.body?.code === '0' && typeof noOrgToken === 'string' && noOrgToken.length === 128,
    describe(noOrgTokenResponse),
  );

  const unauthorizedNoToken = recordResponse('unauthorized-no-token', await request(baseUrl, 'GET', API + '/account/user/list'));
  check(
    'a protected route without an access token answers HTTP 401 with code 10005',
    unauthorizedNoToken.httpStatus === 401 && unauthorizedNoToken.body?.code === '10005' && unauthorizedNoToken.body?.msg === 'access_token 无效',
    describe(unauthorizedNoToken),
  );
  const unauthorizedBadToken = recordResponse('unauthorized-invalid-token', await request(baseUrl, 'GET', API + '/account/user/list', { token: 'not-a-real-token' }));
  check(
    'a protected route with an unknown access token answers HTTP 401 with code 10005',
    unauthorizedBadToken.httpStatus === 401 && unauthorizedBadToken.body?.code === '10005',
    describe(unauthorizedBadToken),
  );
  const bearerOnly = recordResponse(
    'unauthorized-authorization-bearer-only',
    await request(baseUrl, 'GET', API + '/account/user/list', { headers: { authorization: 'Bearer ' + (token || 'missing') } }),
  );
  check(
    'the Java access token travels in x-brainid-access-token, not Authorization: Bearer (Bearer alone is 401)',
    bearerOnly.httpStatus === 401 && bearerOnly.body?.code === '10005',
    describe(bearerOnly),
  );

  const userList = recordResponse('user-list', await get('/account/user/list?current=1&pageSize=10'));
  const initialList = (userList.body?.result?.list || []);
  check(
    'user list returns the two users inside the allowed organization subtree with pagination totals',
    userList.httpStatus === 200 &&
      userList.body?.code === '0' &&
      sameJson(listedIds(userList), [F.user1Id, F.user2Id].sort()) &&
      userList.body?.result?.pagination?.total === 2 &&
      userList.body?.result?.pagination?.totalPages === 1 &&
      userList.body?.result?.pagination?.current === 1,
    describe(userList),
  );
  const listedUser1 = initialList.find((entry) => entry.id === F.user1Id) || {};
  const listedUser2 = initialList.find((entry) => entry.id === F.user2Id) || {};
  check(
    'user list rows match the Java UserPO projection (no lastUpdatePasswordTime, formatted phone, display path)',
    listedUser1.username === F.user1Username &&
      listedUser1.phone === '+8613800000001' &&
      listedUser1.orgDisplayPath === '/BrainID/' + F.orgName &&
      listedUser1.emailVerified === true &&
      listedUser1.phoneVerified === true &&
      listedUser1.authTotal === 0 &&
      listedUser1.dataOrigin === 'input' &&
      listedUser1.status === 'enabled' &&
      listedUser1.avatar === undefined &&
      listedUser1.lastUpdatePasswordTime === undefined &&
      listedUser2.username === F.user2Username &&
      listedUser2.phone === undefined &&
      listedUser2.phoneVerified === false &&
      listedUser2.orgDisplayPath === '/BrainID/' + F.orgName + '/' + F.childOrgName &&
      listedUser2.lastUpdatePasswordTime === undefined,
    JSON.stringify({ listedUser1, listedUser2 }),
  );

  for (const [name, query, expectedIds] of [
    ['user-list-filter-username', '&username=rt_openapi_e2e_user', [F.user1Id, F.user2Id]],
    ['user-list-filter-email', '&email=user1@example', [F.user1Id]],
    ['user-list-filter-phone', '&phone=13800000001', [F.user1Id]],
    ['user-list-filter-status', '&status=enabled', [F.user1Id, F.user2Id]],
    ['user-list-filter-unknown-status', '&status=banana', [F.user1Id, F.user2Id]],
    ['user-list-filter-data-origin', '&dataOrigin=input', [F.user1Id, F.user2Id]],
    ['user-list-filter-org-child', '&organizationId=' + F.childOrgId, [F.user2Id]],
    ['user-list-filter-org-parent', '&organizationId=' + F.orgId, [F.user1Id]],
    ['user-list-filter-org-subtree', '&organizationId=' + F.orgId + '&inclSubOrganization=true', [F.user1Id, F.user2Id]],
  ]) {
    const response = recordResponse(name, await get('/account/user/list?current=1&pageSize=10' + query));
    check(
      name + ' returns ' + expectedIds.join(', '),
      response.httpStatus === 200 && response.body?.code === '0' && sameJson(listedIds(response), [...expectedIds].sort()),
      describe(response),
    );
  }

  const pageTwo = recordResponse('user-list-page-2', await get('/account/user/list?current=2&pageSize=1'));
  check(
    'user list page 2 reports one row and pagination total=2 totalPages=2 current=2',
    pageTwo.httpStatus === 200 &&
      pageTwo.body?.code === '0' &&
      pageTwo.body?.result?.list?.length === 1 &&
      pageTwo.body?.result?.pagination?.total === 2 &&
      pageTwo.body?.result?.pagination?.totalPages === 2 &&
      pageTwo.body?.result?.pagination?.current === 2,
    describe(pageTwo),
  );

  const userGet1 = recordResponse('user-get-user1', await get('/account/user/' + F.user1Id));
  const user1Result = userGet1.body?.result || {};
  check(
    'user get returns the Java UserResult projection with phone, detail and timestamp fields',
    userGet1.httpStatus === 200 &&
      userGet1.body?.code === '0' &&
      user1Result.id === F.user1Id &&
      user1Result.username === F.user1Username &&
      user1Result.phone === '+8613800000001' &&
      user1Result.email === F.user1Email &&
      user1Result.fullName === 'RT OpenAPI E2E User One' &&
      user1Result.nickName === 'rtopenapie2e' &&
      user1Result.idCard === 'RT-OAPI-E2E-ID' &&
      user1Result.address === 'RT OpenAPI E2E Street 1' &&
      user1Result.authTotal === '0' &&
      user1Result.dataOrigin === 'input' &&
      user1Result.externalId === F.user1ExternalId &&
      user1Result.emailVerified === true &&
      user1Result.phoneVerified === true &&
      user1Result.expireDate === '2116-12-31' &&
      user1Result.status === 'enabled' &&
      user1Result.remark === 'openapi e2e fixture' &&
      user1Result.createTime === '2026-01-01T00:00:00' &&
      user1Result.updateTime === '2026-01-02T00:00:00' &&
      user1Result.avatar === undefined,
    JSON.stringify(user1Result),
  );
  recordResponse('user-get-user2', await get('/account/user/' + F.user2Id));
  const userGetOutside = recordResponse('user-get-outside', await get('/account/user/' + F.outsideUserId));
  expectCode('user get refuses a user outside the allowed organization subtree with 10008', userGetOutside, '10008');
  const userGetAdmin = recordResponse('user-get-admin', await get('/account/user/' + F.adminId));
  expectCode('user get hides administrators as user_not_exist (20001)', userGetAdmin, '20001');
  const userGetMissing = recordResponse('user-get-missing', await get('/account/user/missing-user'));
  check(
    'user get answers success without a result for an unknown non-admin id',
    userGetMissing.httpStatus === 200 && userGetMissing.body?.code === '0' && userGetMissing.body?.result === undefined,
    describe(userGetMissing),
  );

  for (const [name, query, expected] of [
    ['user-id-by-external-id', 'externalId=' + F.user1ExternalId, F.user1Id],
    ['user-id-by-username', 'username=' + F.user2Username, F.user2Id],
    ['user-id-by-phone', 'phoneNumber=' + F.user1Phone, F.user1Id],
    ['user-id-by-email', 'email=' + F.user1Email, F.user1Id],
  ]) {
    const response = recordResponse(name, await get('/account/user/user_id?' + query));
    check(
      name + ' resolves ' + expected,
      response.httpStatus === 200 && response.body?.code === '0' && response.body?.result === expected,
      describe(response),
    );
  }
  expectCode('user_id without a lookup parameter answers invalid_parameter (10001)', recordResponse('user-id-without-parameter', await get('/account/user/user_id')), '10001');
  expectCode('user_id for an unknown username answers user_not_exist (20001)', recordResponse('user-id-unknown-username', await get('/account/user/user_id?username=rt_openapi_e2e_missing')), '20001');
  expectCode('user_id for the administrator answers user_not_exist (20001)', recordResponse('user-id-admin-username', await get('/account/user/user_id?username=parsonbyte')), '20001');

  const orgParent = recordResponse('organization-get-parent', await get('/account/organization/' + F.orgId));
  const orgParentResult = orgParent.body?.result || {};
  check(
    'organization get returns the Java OrganizationResult for the allowed parent',
    orgParent.httpStatus === 200 &&
      orgParent.body?.code === '0' &&
      orgParentResult.id === F.orgId &&
      orgParentResult.name === F.orgName &&
      orgParentResult.code === F.orgCode &&
      orgParentResult.order === '9000' &&
      orgParentResult.type === 'department' &&
      orgParentResult.displayPath === '/BrainID/' + F.orgName &&
      orgParentResult.remark === undefined,
    JSON.stringify(orgParentResult),
  );
  recordResponse('organization-get-child', await get('/account/organization/' + F.childOrgId));
  expectCode('organization get refuses the root organization with organization_not_allowed (10007)', recordResponse('organization-get-root', await get('/account/organization/root')), '10007');
  expectCode('organization get for a missing id answers department_not_exist (20002)', recordResponse('organization-get-missing', await get('/account/organization/missing-org')), '20002');

  const orgChildren = recordResponse('organization-children', await get('/account/organization/' + F.orgId + '/lst?current=1&pageSize=10'));
  const childRows = orgChildren.body?.result?.list || [];
  check(
    'organization children lists the two seeded children in order_ order with pagination totals',
    orgChildren.httpStatus === 200 &&
      orgChildren.body?.code === '0' &&
      sameJson(childRows.map((entry) => entry.id), [F.childOrgId, F.deletableOrgId]) &&
      childRows[0]?.type === '部门' &&
      childRows[0]?.isLeaf === true &&
      childRows[0]?.enabled === true &&
      childRows[0]?.parentId === F.orgId &&
      childRows[0]?.externalId === F.childOrgExternalId &&
      orgChildren.body?.result?.pagination?.total === 2 &&
      orgChildren.body?.result?.pagination?.totalPages === 1 &&
      orgChildren.body?.result?.pagination?.current === 1,
    describe(orgChildren),
  );
  expectCode('organization children refuses an organization outside the allowed subtree (10007)', recordResponse('organization-children-root', await get('/account/organization/root/lst?current=1&pageSize=10')), '10007');
  expectCode('organization children for a missing parent answers 20002', recordResponse('organization-children-missing', await get('/account/organization/missing-org/lst?current=1&pageSize=10')), '20002');

  const orgExternal = recordResponse('organization-external-id', await get('/account/organization/' + F.orgExternalId + '/id'));
  check(
    'organization external id resolves the parent organization id',
    orgExternal.httpStatus === 200 && orgExternal.body?.code === '0' && orgExternal.body?.result === F.orgId,
    describe(orgExternal),
  );
  expectCode('organization external id for an unknown external id answers 20002', recordResponse('organization-external-id-missing', await get('/account/organization/rt_openapi_e2e_missing_ext/id')), '20002');

  const emptyAppAccounts = recordResponse('app-account-list-empty', await get('/account/app/account/list?current=1&pageSize=10'));
  check(
    'an empty app account page serialises as an empty result object (Java Page with no content)',
    emptyAppAccounts.httpStatus === 200 && emptyAppAccounts.body?.code === '0' && sameJson(emptyAppAccounts.body?.result, {}),
    describe(emptyAppAccounts),
  );
  expectCode('app account list rejects another appId with client_unauthorized (10004)', recordResponse('app-account-list-other-app-id', await get('/account/app/account/list?current=1&pageSize=10&appId=rt_openapi_e2e_other_app')), '10004');

  if (readonlyToken) {
    const ro = (path) => request(baseUrl, 'GET', API + path, { token: readonlyToken });
    const roPost = (path, body) => request(baseUrl, 'POST', API + path, { token: readonlyToken, body });
    const roPut = (path) => request(baseUrl, 'PUT', API + path, { token: readonlyToken });
    const roUserList = recordResponse('readonly-user-list', await ro('/account/user/list?current=1&pageSize=10'));
    check(
      'a read-only app can call user list because it holds user:read',
      roUserList.httpStatus === 200 && roUserList.body?.code === '0' && sameJson(listedIds(roUserList), [F.user1Id, F.user2Id].sort()),
      describe(roUserList),
    );
    expectCode('read-only app user create is refused with insufficient_scope (10006)', recordResponse('readonly-user-create', await roPost('/account/user/create', { organizationId: F.orgId, username: 'rt_openapi_e2e_ro_denied', password: F.createdPassword, email: 'rt_openapi_e2e_ro_denied@example.test', fullName: 'Readonly Denied' })), '10006');
    expectCode('read-only app organization get is refused with insufficient_scope (10006)', recordResponse('readonly-organization-get', await ro('/account/organization/' + F.orgId)), '10006');
    expectCode('read-only app organization create is refused with insufficient_scope (10006)', recordResponse('readonly-organization-create', await roPost('/account/organization/create', { parentId: F.orgId, name: 'Readonly Denied', code: 'rt_openapi_e2e_ro_denied_org', type: 'department' })), '10006');
    expectCode('read-only app app account list is refused with insufficient_scope (10006)', recordResponse('readonly-app-account-list', await ro('/account/app/account/list?current=1&pageSize=10')), '10006');
    expectCode('read-only app user disable is refused with insufficient_scope (10006)', recordResponse('readonly-user-disable', await roPut('/account/user/disable/' + F.user1Id)), '10006');
  } else {
    check('read-only app access token was issued', false);
  }

  if (noOrgToken) {
    const noorg = (path) => request(baseUrl, 'GET', API + path, { token: noOrgToken });
    const noorgPost = (path, body) => request(baseUrl, 'POST', API + path, { token: noOrgToken, body });
    expectCode('no-organization app user list is refused with organization_not_allowed (10007)', recordResponse('noorg-user-list', await noorg('/account/user/list?current=1&pageSize=10')), '10007');
    expectCode('no-organization app user get is refused with 10007', recordResponse('noorg-user-get', await noorg('/account/user/' + F.user1Id)), '10007');
    expectCode('no-organization app organization get is refused with 10007', recordResponse('noorg-organization-get', await noorg('/account/organization/' + F.orgId)), '10007');
    expectCode('no-organization app organization children is refused with 10007', recordResponse('noorg-organization-children', await noorg('/account/organization/' + F.orgId + '/lst?current=1&pageSize=10')), '10007');
    expectCode('no-organization app user create is refused with 10007', recordResponse('noorg-user-create', await noorgPost('/account/user/create', { organizationId: F.orgId, username: 'rt_openapi_e2e_noorg_denied', password: F.createdPassword, email: 'rt_openapi_e2e_noorg_denied@example.test', fullName: 'Noorg Denied' })), '10007');
    const noorgAccounts = recordResponse('noorg-app-account-list', await noorg('/account/app/account/list?current=1&pageSize=10'));
    check(
      'the no-organization app can still list its own (empty) app accounts',
      noorgAccounts.httpStatus === 200 && noorgAccounts.body?.code === '0' && sameJson(noorgAccounts.body?.result, {}),
      describe(noorgAccounts),
    );
  } else {
    check('no-organization app access token was issued', false);
  }

  // User lifecycle on routes whose Java implementation succeeds.
  const createUserResponse = recordResponse(
    'user-create',
    await send('POST', '/account/user/create', {
      organizationId: F.orgId,
      username: F.createdUsername,
      password: F.createdPassword,
      email: F.createdEmail,
      phone: F.createdPhone,
      fullName: 'RT OpenAPI E2E Created User',
      nickName: 'created',
      remark: 'created via openapi e2e',
    }),
  );
  check(
    'user create answers success (code 0) without a result',
    createUserResponse.httpStatus === 200 && createUserResponse.body?.code === '0' && createUserResponse.body?.result === undefined,
    describe(createUserResponse),
  );

  const createdList = recordResponse('user-list-after-create', await get('/account/user/list?current=1&pageSize=10&username=' + F.createdUsername));
  const createdRow = (createdList.body?.result?.list || [])[0] || {};
  const createdId = typeof createdRow.id === 'string' ? createdRow.id : null;
  observations.createdUserFound = Boolean(createdId);
  check(
    'the created user appears in user list with Java defaults (avatar, verified flags, formatted phone, no lastUpdatePasswordTime)',
    createdList.httpStatus === 200 &&
      createdList.body?.code === '0' &&
      createdList.body?.result?.list?.length === 1 &&
      createdList.body?.result?.pagination?.total === 1 &&
      typeof createdId === 'string' &&
      createdRow.username === F.createdUsername &&
      createdRow.fullName === 'RT OpenAPI E2E Created User' &&
      createdRow.email === F.createdEmail &&
      createdRow.phone === '+8613800000999' &&
      createdRow.emailVerified === true &&
      createdRow.phoneVerified === true &&
      createdRow.avatar === 'https://joeschmoe.io/api/v1/random' &&
      createdRow.dataOrigin === 'input' &&
      createdRow.status === 'enabled' &&
      createdRow.authTotal === 0 &&
      createdRow.orgDisplayPath === '/BrainID/' + F.orgName &&
      createdRow.lastUpdatePasswordTime === undefined,
    JSON.stringify(createdRow),
  );

  if (createdId) {
    const createdGet = recordResponse('user-get-created', await get('/account/user/' + createdId));
    const createdResult = createdGet.body?.result || {};
    check(
      'the created user detail carries defaults expireDate=2116-12-31, authTotal="0", avatar and verification flags',
      createdGet.httpStatus === 200 &&
        createdGet.body?.code === '0' &&
        createdResult.id === createdId &&
        createdResult.username === F.createdUsername &&
        createdResult.email === F.createdEmail &&
        createdResult.phone === '+8613800000999' &&
        createdResult.fullName === 'RT OpenAPI E2E Created User' &&
        createdResult.nickName === 'created' &&
        createdResult.remark === 'created via openapi e2e' &&
        createdResult.avatar === 'https://joeschmoe.io/api/v1/random' &&
        createdResult.dataOrigin === 'input' &&
        createdResult.status === 'enabled' &&
        createdResult.authTotal === '0' &&
        createdResult.emailVerified === true &&
        createdResult.phoneVerified === true &&
        createdResult.expireDate === '2116-12-31',
      JSON.stringify(createdResult),
    );
    const createdIdLookup = recordResponse('user-id-created', await get('/account/user/user_id?username=' + F.createdUsername));
    check(
      'user_id resolves the newly created user',
      createdIdLookup.httpStatus === 200 && createdIdLookup.body?.code === '0' && createdIdLookup.body?.result === createdId,
      describe(createdIdLookup),
    );

    expectCode('user disable answers success', recordResponse('user-disable-created', await send('PUT', '/account/user/disable/' + createdId)), '0');
    const disabledGet = recordResponse('user-get-created-disabled', await get('/account/user/' + createdId));
    check(
      'user get shows status disabled after disable',
      disabledGet.httpStatus === 200 && disabledGet.body?.result?.status === 'disabled',
      describe(disabledGet),
    );
    expectCode('user enable answers success', recordResponse('user-enable-created', await send('PUT', '/account/user/enable/' + createdId)), '0');
    const enabledGet = recordResponse('user-get-created-enabled', await get('/account/user/' + createdId));
    check(
      'user get shows status enabled after enable',
      enabledGet.httpStatus === 200 && enabledGet.body?.result?.status === 'enabled',
      describe(enabledGet),
    );

    const createAccount = recordResponse(
      'app-account-create',
      await send('POST', '/account/app/account/create', {
        appId: F.appId,
        userId: createdId,
        account: F.appAccountName,
        defaulted: true,
      }),
    );
    check(
      'app account create answers success (code 0) without a result',
      createAccount.httpStatus === 200 && createAccount.body?.code === '0' && createAccount.body?.result === undefined,
      describe(createAccount),
    );
    const accountList = recordResponse('app-account-list-after-create', await get('/account/app/account/list?current=1&pageSize=10'));
    const accountRow = (accountList.body?.result?.list || [])[0] || {};
    const accountId = typeof accountRow.id === 'string' ? accountRow.id : null;
    check(
      'app account list joins user and app fields for the created account',
      accountList.httpStatus === 200 &&
        accountList.body?.code === '0' &&
        accountList.body?.result?.list?.length === 1 &&
        accountList.body?.result?.pagination?.total === 1 &&
        typeof accountId === 'string' &&
        accountRow.appId === F.appId &&
        accountRow.appName === F.appName &&
        accountRow.appProtocol === 'OIDC' &&
        accountRow.appTemplate === 'OIDC' &&
        accountRow.appType === 'standard' &&
        accountRow.userId === createdId &&
        accountRow.username === F.createdUsername &&
        accountRow.account === F.appAccountName,
      JSON.stringify(accountRow),
    );

    for (const [name, query] of [
      ['app-account-list-filter-user-id', '&userId=' + createdId],
      ['app-account-list-filter-account', '&account=' + F.appAccountName],
      ['app-account-list-filter-username', '&username=' + F.createdUsername],
      ['app-account-list-filter-app-name', '&appName=RT%20OpenAPI'],
    ]) {
      const filtered = recordResponse(name, await get('/account/app/account/list?current=1&pageSize=10' + query));
      check(
        name + ' returns the created account',
        filtered.httpStatus === 200 && filtered.body?.code === '0' && filtered.body?.result?.list?.length === 1 && filtered.body?.result?.list?.[0]?.id === accountId,
        describe(filtered),
      );
    }

    expectCode('a duplicate app account is refused with internal_server_error (10002)', recordResponse('app-account-create-duplicate', await send('POST', '/account/app/account/create', { appId: F.appId, userId: createdId, account: F.appAccountName })), '10002');
    expectCode('a second defaulted app account for the same user is refused with 10002', recordResponse('app-account-create-default-conflict', await send('POST', '/account/app/account/create', { appId: F.appId, userId: createdId, account: 'rt_openapi_e2e_account_second', defaulted: true })), '10002');
    expectCode('app account create for another appId is refused with client_unauthorized (10004)', recordResponse('app-account-create-other-app-id', await send('POST', '/account/app/account/create', { appId: 'rt_openapi_e2e_other_app', userId: createdId, account: 'rt_openapi_e2e_other_account' })), '10004');

    if (accountId) {
      expectCode('app account delete answers success', recordResponse('app-account-delete', await send('DELETE', '/account/app/account/delete/' + accountId)), '0');
      const afterDelete = recordResponse('app-account-list-after-delete', await get('/account/app/account/list?current=1&pageSize=10'));
      check(
        'app account list is empty after deleting the account',
        afterDelete.httpStatus === 200 && afterDelete.body?.code === '0' && sameJson(afterDelete.body?.result, {}),
        describe(afterDelete),
      );
      expectCode('deleting the app account again answers internal_server_error (10002)', recordResponse('app-account-delete-again', await send('DELETE', '/account/app/account/delete/' + accountId)), '10002');
    } else {
      check('app account id was present for delete', false);
    }

    expectCode('user delete answers success', recordResponse('user-delete-created', await send('DELETE', '/account/user/delete/' + createdId)), '0');
    const deletedGet = recordResponse('user-get-created-after-delete', await get('/account/user/' + createdId));
    check(
      'user get after delete answers success without a result',
      deletedGet.httpStatus === 200 && deletedGet.body?.code === '0' && deletedGet.body?.result === undefined,
      describe(deletedGet),
    );
    expectCode('deleting the user again answers user_not_exist (20001)', recordResponse('user-delete-created-again', await send('DELETE', '/account/user/delete/' + createdId)), '20001');
    const listAfterDelete = recordResponse('user-list-after-delete', await get('/account/user/list?current=1&pageSize=10&username=' + F.createdUsername));
    check(
      'user list returns an empty result object after the created user is deleted',
      listAfterDelete.httpStatus === 200 && listAfterDelete.body?.code === '0' && sameJson(listAfterDelete.body?.result, {}),
      describe(listAfterDelete),
    );
  }

  expectCode('user create without phone or email answers 20007', recordResponse('user-create-no-contact', await send('POST', '/account/user/create', { organizationId: F.orgId, username: 'rt_openapi_e2e_nocontact', password: F.createdPassword, fullName: 'No Contact' })), '20007');
  expectCode('user create with an invalid phone answers 20006', recordResponse('user-create-bad-phone', await send('POST', '/account/user/create', { organizationId: F.orgId, username: 'rt_openapi_e2e_bad_phone', password: F.createdPassword, phone: '12', fullName: 'Bad Phone' })), '20006');
  expectCode('user create with a duplicate username answers 20010', recordResponse('user-create-duplicate-username', await send('POST', '/account/user/create', { organizationId: F.orgId, username: F.user1Username, password: F.createdPassword, email: 'rt_openapi_e2e_dupe_username@example.test', fullName: 'Dup Username' })), '20010');
  expectCode('user create with a duplicate email answers 20009', recordResponse('user-create-duplicate-email', await send('POST', '/account/user/create', { organizationId: F.orgId, username: 'rt_openapi_e2e_dupe_email', password: F.createdPassword, email: F.user1Email, fullName: 'Dup Email' })), '20009');
  expectCode('user create with a duplicate phone answers 20008', recordResponse('user-create-duplicate-phone', await send('POST', '/account/user/create', { organizationId: F.orgId, username: 'rt_openapi_e2e_dupe_phone', password: F.createdPassword, phone: F.user1Phone, fullName: 'Dup Phone' })), '20008');
  expectCode('user create with a missing organization answers 20002', recordResponse('user-create-missing-organization', await send('POST', '/account/user/create', { organizationId: 'rt_openapi_e2e_missing_org', username: 'rt_openapi_e2e_missing_org_user', password: F.createdPassword, email: 'rt_openapi_e2e_missing_org@example.test', fullName: 'Missing Org' })), '20002');
  expectCode('user create with an organization outside the allowed subtree answers 10007', recordResponse('user-create-outside-organization', await send('POST', '/account/user/create', { organizationId: 'root', username: 'rt_openapi_e2e_root_org_user', password: F.createdPassword, email: 'rt_openapi_e2e_root_org@example.test', fullName: 'Root Org' })), '10007');
  expectCode('user create with a weak password answers internal_server_error (10002) in both implementations', recordResponse('user-create-weak-password', await send('POST', '/account/user/create', { organizationId: F.orgId, username: 'rt_openapi_e2e_weak_password', password: '123', email: 'rt_openapi_e2e_weak@example.test', fullName: 'Weak Password' })), '10002');
  expectCode('user disable of the administrator answers 20001', recordResponse('user-disable-admin', await send('PUT', '/account/user/disable/' + F.adminId)), '20001');
  expectCode('user disable of a missing user answers 20001', recordResponse('user-disable-missing', await send('PUT', '/account/user/disable/missing-user')), '20001');
  expectCode('user disable of a user outside the allowed subtree answers 10008', recordResponse('user-disable-outside', await send('PUT', '/account/user/disable/' + F.outsideUserId)), '10008');
  expectCode('user delete of the administrator answers 20001', recordResponse('user-delete-admin', await send('DELETE', '/account/user/delete/' + F.adminId)), '20001');
  expectCode('user delete of a user outside the allowed subtree answers 10008', recordResponse('user-delete-outside', await send('DELETE', '/account/user/delete/' + F.outsideUserId)), '10008');
  expectCode('user update of a missing user answers 20001', recordResponse('user-update-missing', await send('PUT', '/account/user/update', { id: 'missing-user', fullName: 'Nobody' })), '20001');
  expectCode('user update of a user outside the allowed subtree answers 10008', recordResponse('user-update-outside', await send('PUT', '/account/user/update', { id: F.outsideUserId, fullName: 'Outside' })), '10008');

  const accountOrphan = recordResponse('app-account-create-missing-user', await send('POST', '/account/app/account/create', { appId: F.appId, userId: 'missing-user', account: 'rt_openapi_e2e_orphan_account', defaulted: false }));
  check(
    'app account create does not validate that the user exists (Java inserts the row)',
    accountOrphan.httpStatus === 200 && accountOrphan.body?.code === '0',
    describe(accountOrphan),
  );
  recordResponse('app-account-list-after-orphan', await get('/account/app/account/list?current=1&pageSize=10'));

  // Organization lifecycle on seeded rows (Java create/enable/disable are broken; see javaDefects).
  expectCode('organization update renames the seeded child', recordResponse('organization-update-child', await send('PUT', '/account/organization/update', { id: F.childOrgId, name: 'RT OpenAPI E2E Child Renamed', type: 'group', order: '30', enabled: false, desc: 'updated child' })), '0');
  const orgChildAfterUpdate = recordResponse('organization-get-child-after-update', await get('/account/organization/' + F.childOrgId));
  const orgChildAfterUpdateResult = orgChildAfterUpdate.body?.result || {};
  check(
    'organization update rewrites name, displayPath, order, type and remark of a leaf',
    orgChildAfterUpdate.httpStatus === 200 &&
      orgChildAfterUpdate.body?.code === '0' &&
      orgChildAfterUpdateResult.name === 'RT OpenAPI E2E Child Renamed' &&
      orgChildAfterUpdateResult.displayPath === '/BrainID/' + F.orgName + '/RT OpenAPI E2E Child Renamed' &&
      orgChildAfterUpdateResult.order === '30' &&
      orgChildAfterUpdateResult.type === 'group' &&
      orgChildAfterUpdateResult.remark === 'updated child',
    JSON.stringify(orgChildAfterUpdateResult),
  );
  const childrenAfterUpdate = recordResponse('organization-children-after-update', await get('/account/organization/' + F.orgId + '/lst?current=1&pageSize=10'));
  const childrenAfterUpdateRows = childrenAfterUpdate.body?.result?.list || [];
  check(
    'organization children show the renamed child (disabled, order 30, type 集团) and the untouched deletable sibling',
    childrenAfterUpdateRows.length === 2 &&
      childrenAfterUpdateRows[0]?.id === F.childOrgId &&
      childrenAfterUpdateRows[0]?.name === 'RT OpenAPI E2E Child Renamed' &&
      childrenAfterUpdateRows[0]?.enabled === false &&
      childrenAfterUpdateRows[0]?.order === 30 &&
      childrenAfterUpdateRows[0]?.type === '集团' &&
      childrenAfterUpdateRows[1]?.id === F.deletableOrgId &&
      childrenAfterUpdateRows[1]?.enabled === true,
    JSON.stringify(childrenAfterUpdateRows),
  );
  expectCode('organization update of a missing organization answers 20002', recordResponse('organization-update-missing', await send('PUT', '/account/organization/update', { id: 'missing-org', name: 'Ghost', type: 'department' })), '20002');
  expectCode('organization delete with children answers department_has_sub_department (20004)', recordResponse('organization-delete-with-children', await send('DELETE', '/account/organization/delete/' + F.orgId)), '20004');
  expectCode('organization delete with active members answers department_has_user (20005)', recordResponse('organization-delete-with-member', await send('DELETE', '/account/organization/delete/' + F.childOrgId)), '20005');
  expectCode('organization disable of a missing organization answers 20002', recordResponse('organization-disable-missing', await send('PUT', '/account/organization/disable/missing-org')), '20002');
  expectCode('organization create under the root organization answers 10007', recordResponse('organization-create-under-root', await send('POST', '/account/organization/create', { parentId: 'root', name: 'Root Child', code: 'rt_openapi_e2e_root_child', type: 'department' })), '10007');
  expectCode('organization create under a missing parent answers 20002', recordResponse('organization-create-missing-parent', await send('POST', '/account/organization/create', { parentId: 'missing-parent', name: 'Ghost', code: 'rt_openapi_e2e_ghost_org', type: 'department' })), '20002');
  expectCode('organization update of the deletable leaf answers success', recordResponse('organization-update-deletable', await send('PUT', '/account/organization/update', { id: F.deletableOrgId, name: 'RT OpenAPI E2E Deletable Renamed', type: 'department' })), '0');
  recordResponse('organization-get-deletable-after-update', await get('/account/organization/' + F.deletableOrgId));
  expectCode('organization delete of an empty leaf answers success', recordResponse('organization-delete-deletable', await send('DELETE', '/account/organization/delete/' + F.deletableOrgId)), '0');
  expectCode('organization get after delete answers 20002', recordResponse('organization-get-deleted', await get('/account/organization/' + F.deletableOrgId)), '20002');
  expectCode('organization delete again answers 20002', recordResponse('organization-delete-deletable-again', await send('DELETE', '/account/organization/delete/' + F.deletableOrgId)), '20002');
  expectCode('organization external id after delete answers 20002', recordResponse('organization-external-id-deleted', await get('/account/organization/' + F.deletableOrgExternalId + '/id')), '20002');
  const childrenAfterDelete = recordResponse('organization-children-after-delete', await get('/account/organization/' + F.orgId + '/lst?current=1&pageSize=10'));
  check(
    'organization children omit the deleted leaf and keep the renamed child',
    (childrenAfterDelete.body?.result?.list || []).length === 1 && childrenAfterDelete.body?.result?.list?.[0]?.id === F.childOrgId,
    describe(childrenAfterDelete),
  );

  const failures = checks.filter((entry) => !entry.ok);
  return {
    baseUrl,
    passed: failures.length === 0,
    observations,
    steps,
    checks: { total: checks.length, passed: checks.length - failures.length, failures },
  };
}

async function runDefectProbes(baseUrl) {
  resetFixture();
  const tokenResponse = await request(baseUrl, 'POST', API + '/auth/access_token', {
    body: { client_id: F.clientId, client_secret: F.clientSecret },
  });
  const token = tokenResponse.body && typeof tokenResponse.body.access_token === 'string' ? tokenResponse.body.access_token : null;
  const call = async (method, path, options = {}) =>
    responseStep(await request(baseUrl, method, API + path, { token, ...options }));
  const probes = {};
  probes.userUpdateSuccessPath = await call('PUT', '/account/user/update', { body: { id: F.user1Id, fullName: 'RT OpenAPI E2E User One Updated' } });
  probes.userGetAfterUpdate = await call('GET', '/account/user/' + F.user1Id);
  probes.organizationCreateSuccessPath = await call('POST', '/account/organization/create', {
    body: { parentId: F.orgId, name: F.createdOrgName, code: F.createdOrgCode, type: 'department', externalId: F.createdOrgExternalId, order: '10', enabled: true, desc: 'created org remark' },
  });
  probes.organizationIdByExternalAfterCreate = await call('GET', '/account/organization/' + F.createdOrgExternalId + '/id');
  probes.organizationDisableSuccessPath = await call('PUT', '/account/organization/disable/' + F.deletableOrgId);
  probes.organizationChildrenAfterDisable = await call('GET', '/account/organization/' + F.orgId + '/lst?current=1&pageSize=10');
  probes.organizationEnableSuccessPath = await call('PUT', '/account/organization/enable/' + F.deletableOrgId);
  probes.validationUserCreateEmpty = await call('POST', '/account/user/create', { body: {} });
  probes.validationOrganizationCreateEmpty = await call('POST', '/account/organization/create', { body: {} });
  probes.validationAppAccountCreateEmpty = await call('POST', '/account/app/account/create', { body: {} });
  probes.validationUserCreateBadEmail = await call('POST', '/account/user/create', {
    body: { organizationId: F.orgId, username: 'rt_openapi_e2e_bad_email', password: F.createdPassword, email: 'not-an-email', fullName: 'Bad Email' },
  });
  probes.validationUserListBadPage = await call('GET', '/account/user/list?current=0&pageSize=10');
  probes.validationOrganizationChildrenBadPage = await call('GET', '/account/organization/' + F.orgId + '/lst?current=0&pageSize=10');
  probes.validationMalformedJson = await call('POST', '/account/user/create', { rawBody: '{oops', headers: { 'content-type': 'application/json' } });
  probes.tokenPlainTextContentType = await call('POST', '/auth/access_token', {
    rawBody: JSON.stringify({ client_id: F.clientId, client_secret: F.clientSecret }),
    headers: { 'content-type': 'text/plain' },
  });
  return probes;
}

async function runInterop(javaBase, rustBase) {
  const checks = [];
  const check = (name, ok, detail) => {
    checks.push(ok ? { name, ok: true } : { name, ok: false, detail: detail === undefined ? undefined : String(detail) });
  };
  resetFixture();
  const javaTokenResponse = await request(javaBase, 'POST', API + '/auth/access_token', {
    body: { client_id: F.clientId, client_secret: F.clientSecret },
  });
  const javaToken = typeof javaTokenResponse.body?.access_token === 'string' ? javaTokenResponse.body.access_token : null;
  const rustAccepted = await request(rustBase, 'GET', API + '/account/user/list?current=1&pageSize=10', { token: javaToken });
  check(
    'Rust accepts an access token issued by Java from the shared Redis store',
    rustAccepted.httpStatus === 200 && rustAccepted.body?.code === '0' && sameJson(listedIds(rustAccepted), [F.user1Id, F.user2Id].sort()),
    'status=' + rustAccepted.httpStatus + ' body=' + JSON.stringify(rustAccepted.body),
  );
  const rustReuse = await request(rustBase, 'POST', API + '/auth/access_token', {
    body: { client_id: F.clientId, client_secret: F.clientSecret },
  });
  check(
    'Rust reads the Java-serialized index and returns the same access token',
    rustReuse.httpStatus === 200 && rustReuse.body?.access_token === javaToken && Number.isInteger(rustReuse.body?.expires_in) && rustReuse.body.expires_in > 0,
    'status=' + rustReuse.httpStatus,
  );

  resetFixture();
  const rustTokenResponse = await request(rustBase, 'POST', API + '/auth/access_token', {
    body: { client_id: F.clientId, client_secret: F.clientSecret },
  });
  const rustToken = typeof rustTokenResponse.body?.access_token === 'string' ? rustTokenResponse.body.access_token : null;
  const javaAccepted = await request(javaBase, 'GET', API + '/account/user/list?current=1&pageSize=10', { token: rustToken });
  check(
    'Java accepts an access token issued by Rust from the shared Redis store',
    javaAccepted.httpStatus === 200 && javaAccepted.body?.code === '0' && sameJson(listedIds(javaAccepted), [F.user1Id, F.user2Id].sort()),
    'status=' + javaAccepted.httpStatus + ' body=' + JSON.stringify(javaAccepted.body),
  );
  const javaReuse = await request(javaBase, 'POST', API + '/auth/access_token', {
    body: { client_id: F.clientId, client_secret: F.clientSecret },
  });
  check(
    'Java reads the Rust-written index and returns the same access token',
    javaReuse.httpStatus === 200 && javaReuse.body?.access_token === rustToken && Number.isInteger(javaReuse.body?.expires_in) && javaReuse.body.expires_in > 0,
    'status=' + javaReuse.httpStatus,
  );

  const failures = checks.filter((entry) => !entry.ok);
  return { passed: failures.length === 0, checks: { total: checks.length, passed: checks.length - failures.length, failures } };
}

function javaDefectProbesReproduced(probes) {
  const errorCodes = [
    'userUpdateSuccessPath',
    'organizationCreateSuccessPath',
    'organizationDisableSuccessPath',
    'organizationEnableSuccessPath',
    'validationUserCreateEmpty',
    'validationOrganizationCreateEmpty',
    'validationAppAccountCreateEmpty',
    'validationUserCreateBadEmail',
    'validationUserListBadPage',
    'validationOrganizationChildrenBadPage',
    'validationMalformedJson',
    'tokenPlainTextContentType',
  ];
  return (
    errorCodes.every((name) => probes[name]?.body?.code === '10002') &&
    probes.userGetAfterUpdate?.body?.result?.fullName === 'RT OpenAPI E2E User One' &&
    probes.organizationIdByExternalAfterCreate?.body?.code === '20002' &&
    probes.organizationChildrenAfterDisable?.body?.result?.list?.some(
      (entry) => entry.id === F.deletableOrgId && entry.enabled === true,
    )
  );
}

function rustDefectProbesHealthy(probes) {
  const validationCodes = [
    'validationUserCreateEmpty',
    'validationOrganizationCreateEmpty',
    'validationAppAccountCreateEmpty',
    'validationUserCreateBadEmail',
    'validationUserListBadPage',
    'validationOrganizationChildrenBadPage',
    'validationMalformedJson',
  ];
  return (
    probes.userUpdateSuccessPath?.body?.code === '0' &&
    probes.userGetAfterUpdate?.body?.result?.fullName === 'RT OpenAPI E2E User One Updated' &&
    probes.organizationCreateSuccessPath?.body?.code === '0' &&
    probes.organizationIdByExternalAfterCreate?.body?.code === '0' &&
    probes.organizationIdByExternalAfterCreate?.body?.result === '<uuid>' &&
    probes.organizationDisableSuccessPath?.body?.code === '0' &&
    probes.organizationChildrenAfterDisable?.body?.result?.list?.some(
      (entry) => entry.id === F.deletableOrgId && entry.enabled === false,
    ) &&
    probes.organizationEnableSuccessPath?.body?.code === '0' &&
    validationCodes.every((name) => probes[name]?.body?.code === '10001') &&
    probes.tokenPlainTextContentType?.body?.code === '0'
  );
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
  const bases = args.map((argument) => argument.replace(/\/+$/, ''));
  for (const base of bases) {
    const parsed = new URL(base);
    if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
      throw new Error('base URL must be http(s): ' + base);
    }
  }

  const outcomes = [];
  for (const base of bases) {
    outcomes.push(await runFlow(base));
  }

  if (outcomes.length === 1) {
    const outcome = outcomes[0];
    const defects = await runDefectProbes(outcomes[0].baseUrl);
    console.log(JSON.stringify({ ...outcome, javaDefects: defects }, null, 2));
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
  const javaDefects = await runDefectProbes(java.baseUrl);
  const rustDefects = await runDefectProbes(rust.baseUrl);
  const interop = await runInterop(java.baseUrl, rust.baseUrl);
  const match = diffs.length === 0 && java.passed && rust.passed && interop.passed;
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
    interop,
    javaDefects: {
      reproduced: javaDefectProbesReproduced(javaDefects),
      rustHealthy: rustDefectProbesHealthy(rustDefects),
      steps: { java: javaDefects, rust: rustDefects },
      note:
        'Reported separately and excluded from match: Java answers 10002 on routes that fail before their handler completes (user update NPE in the audit Target builder, organization create inserting a null path_, organization enable/disable updating outside a transaction), and maps request-validation failures (MethodArgumentNotValidException, malformed JSON, wrong content type) through the generic Exception handler to 10002 instead of 10001. Rust completes the mutations and answers 10001 with localized validation messages.',
    },
  };
  console.log(JSON.stringify(summary, null, 2));
  process.exitCode = match ? 0 : 1;
}

main().catch((error) => {
  console.error('e2e-openapi-flow: ' + (error && error.stack ? error.stack : error));
  process.exit(1);
});
