#!/usr/bin/env node












import { execFileSync } from 'node:child_process';
import crypto from 'node:crypto';
import { FIXTURE } from './e2e-oidc-app-fixture.mjs';

const PG_CONTAINER = process.env.BRAINID_E2E_PG_CONTAINER || 'brainid-local-middleware-postgres-1';
const PG_USER = process.env.BRAINID_E2E_PG_USER || 'brainid';
const PG_DB = process.env.BRAINID_E2E_PG_DB || 'brainid';
const REDIS_CONTAINER = process.env.BRAINID_E2E_REDIS_CONTAINER || 'brainid-local-middleware-redis-1';
const REDIS_DB = process.env.BRAINID_E2E_REDIS_DB || '9';
const cleanup = process.argv.includes('--cleanup');

function sqlString(value) {
  return "'" + String(value).replaceAll("'", "''") + "'";
}

function runSql(sql) {
  execFileSync(
    'docker',
    ['exec', '-i', PG_CONTAINER, 'psql', '-v', 'ON_ERROR_STOP=1', '-q', '-U', PG_USER, '-d', PG_DB],
    { input: sql, stdio: ['pipe', 'inherit', 'inherit'] },
  );
}

function clearFixtureConsent() {
  const scan = execFileSync(
    'docker',
    ['exec', REDIS_CONTAINER, 'redis-cli', '-n', REDIS_DB, '--raw', '--scan', '--pattern',
      'brainid:token:consent:' + FIXTURE.appId + ':*'],
    { encoding: 'utf8' },
  );
  const keys = scan.split(/\r?\n/).map((line) => line.trim()).filter(Boolean);
  const bdScan = execFileSync(
    'docker',
    ['exec', REDIS_CONTAINER, 'redis-cli', '-n', REDIS_DB, '--raw', '--scan', '--pattern', 'brainid:bdtoken:v1:oauth2:consent:*'],
    { encoding: 'utf8' },
  );
  for (const key of bdScan.split(/\r?\n/).map((line) => line.trim()).filter(Boolean)) {
    const value = execFileSync(
      'docker',
      ['exec', REDIS_CONTAINER, 'redis-cli', '-n', REDIS_DB, '--raw', 'GET', key],
      { encoding: 'utf8' },
    );
    if (value.includes(FIXTURE.appId)) keys.push(key);
  }
  if (keys.length > 0) {
    execFileSync('docker', ['exec', REDIS_CONTAINER, 'redis-cli', '-n', REDIS_DB, 'DEL', ...keys], {
      stdio: ['ignore', 'ignore', 'inherit'],
    });
  }
}

const deleteSql = [
  'BEGIN;',
  'DELETE FROM brainid_app_access_policy WHERE app_id = ' + sqlString(FIXTURE.appId) + ' OR id_ = ' + sqlString('rt_oidc_e2e_admin_policy') + ';',
  'DELETE FROM brainid_app_cert WHERE app_id = ' + sqlString(FIXTURE.appId) + ' OR id_ = ' + sqlString(FIXTURE.certId) + ';',
  'DELETE FROM brainid_app_oidc_config WHERE app_id = ' + sqlString(FIXTURE.appId) + ' OR id_ = ' + sqlString(FIXTURE.configId) + ';',
  'DELETE FROM brainid_app WHERE id_ = ' + sqlString(FIXTURE.appId) + ' OR code_ = ' + sqlString(FIXTURE.appCode) + ';',
  'COMMIT;',
  '',
].join('\n');

if (cleanup) {
  runSql(deleteSql);
  clearFixtureConsent();
  console.log('removed OIDC E2E fixture ' + FIXTURE.appCode + ' and its consent keys');
  process.exit(0);
}

const { privateKey, publicKey } = crypto.generateKeyPairSync('rsa', {
  modulusLength: 2048,
  publicKeyEncoding: { type: 'spki', format: 'pem' },
  privateKeyEncoding: { type: 'pkcs8', format: 'pem' },
});
if (privateKey.includes('$e2e$') || publicKey.includes('$e2e$')) {
  throw new Error('unexpected PEM content');
}

const sql = [
  deleteSql,
  'BEGIN;',
  'INSERT INTO brainid_app (id_, name_, code_, client_id, client_secret, protocol_, type_, template_, icon_, init_login_type, init_login_url, authorization_type, is_configured, is_enabled, create_by, create_time, update_by, update_time, remark_, is_deleted, open_api_scopes, open_api_organization_ids, logout_notification_url) VALUES (' + [
    sqlString(FIXTURE.appId), sqlString(FIXTURE.appName), sqlString(FIXTURE.appCode),
    sqlString(FIXTURE.clientId), sqlString(FIXTURE.clientSecret), sqlString('OIDC'), sqlString('standard'),
    sqlString('oidc'), 'NULL', 'NULL', 'NULL', sqlString('authorization'), 'true', 'true',
    sqlString('rt_oidc_e2e'), 'CURRENT_TIMESTAMP', sqlString('rt_oidc_e2e'), 'CURRENT_TIMESTAMP',
    sqlString('round10 oidc e2e fixture'), 'false', 'NULL', 'NULL', sqlString('http://127.0.0.1:1990/connect/logout'),
  ].join(', ') + ');',
  'INSERT INTO brainid_app_access_policy (id_, app_id, subject_id, subject_type, is_enabled, create_by, update_by, is_deleted, create_time, update_time) SELECT ' + [
    sqlString('rt_oidc_e2e_admin_policy'), sqlString(FIXTURE.appId),
  ].join(', ') + ", u.id_, 'USER', TRUE, 'rt_oidc_e2e', 'rt_oidc_e2e', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP FROM brainid_user u WHERE u.username_ = 'parsonbyte' AND COALESCE(u.is_deleted, false) = false LIMIT 1;",
  'INSERT INTO brainid_app_oidc_config (id_, app_id, client_auth_methods, auth_grant_types, response_types, redirect_uris, post_logout_redirect_uris, grant_scopes, require_auth_consent, require_proof_key, token_endpoint_auth_signing_algorithm, authorization_code_time_to_live, device_code_time_to_live, refresh_token_time_to_live, id_token_time_to_live, access_token_time_to_live, id_token_signature_algorithm, access_token_format, reuse_refresh_token, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES (' + [
    sqlString(FIXTURE.configId), sqlString(FIXTURE.appId),
    sqlString(JSON.stringify(['client_secret_basic', 'client_secret_post'])) + '::json',
    sqlString(JSON.stringify(['authorization_code', 'refresh_token', 'password', 'implicit', 'urn:ietf:params:oauth:grant-type:device_code'])) + '::json',
    sqlString(JSON.stringify(['code', 'token', 'id_token', 'token id_token'])) + '::json',
    sqlString(JSON.stringify([FIXTURE.redirectUri])),
    sqlString(JSON.stringify([FIXTURE.postLogoutRedirectUri])),
    sqlString(JSON.stringify(['openid', 'profile', 'email', 'phone'])) + '::json',
    'false', 'false', sqlString('RS256'),
    String(FIXTURE.authorizationCodeTtlSeconds * 1_000_000_000),
    String(FIXTURE.deviceCodeTtlSeconds * 1_000_000_000),
    String(FIXTURE.refreshTokenTtlSeconds * 1_000_000_000),
    String(FIXTURE.idTokenTtlSeconds * 1_000_000_000),
    String(FIXTURE.accessTokenTtlSeconds * 1_000_000_000),
    sqlString('RS256'), sqlString('self-contained'), 'false',
    sqlString('rt_oidc_e2e'), 'CURRENT_TIMESTAMP', sqlString('rt_oidc_e2e'), 'CURRENT_TIMESTAMP',
    sqlString('round10 oidc e2e fixture'), 'false',
  ].join(', ') + ');',
  'INSERT INTO brainid_app_cert (id_, app_id, sign_algo, key_long, private_key, public_key, cert_, using_type, create_by, create_time, update_by, update_time, is_deleted) VALUES (' + [
    sqlString(FIXTURE.certId), sqlString(FIXTURE.appId), sqlString('SHA256WITHRSA'), '2048',
    '$e2e$' + privateKey + '$e2e$', '$e2e$' + publicKey + '$e2e$', 'NULL', sqlString('oidc_jwk'),
    sqlString('rt_oidc_e2e'), 'CURRENT_TIMESTAMP', sqlString('rt_oidc_e2e'), 'CURRENT_TIMESTAMP', 'false',
  ].join(', ') + ');',
  'COMMIT;',
  '',
].join('\n');

runSql(sql);
clearFixtureConsent();
console.log('seeded OIDC E2E fixture app=' + FIXTURE.appCode + ' client=' + FIXTURE.clientId + ' (kid ' + FIXTURE.certId + ')');
