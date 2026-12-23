#!/usr/bin/env node
// Seeds or removes the temporary CAS fixture used by e2e-cas-flow.mjs.
//
// Usage:
//   node rust/scripts/e2e-cas-seed.mjs            # upsert the fixture app and CAS config
//   node rust/scripts/e2e-cas-seed.mjs --cleanup  # delete the fixture rows and CAS Redis keys
//
// Requires Docker access to the local PostgreSQL container. Override names with
// BRAINID_E2E_PG_CONTAINER, BRAINID_E2E_PG_USER, BRAINID_E2E_PG_DB,
// BRAINID_E2E_REDIS_CONTAINER, BRAINID_E2E_REDIS_DB.

import { execFileSync } from 'node:child_process';
import { FIXTURE } from './e2e-cas-fixture.mjs';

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

function clearCasRedisKeys() {
  const keys = new Set();
  for (const pattern of ['brainid:protocol:cas:*', 'protocol:cas:*']) {
    const scan = execFileSync(
      'docker',
      ['exec', REDIS_CONTAINER, 'redis-cli', '-n', REDIS_DB, '--raw', '--scan', '--pattern', pattern],
      { encoding: 'utf8' },
    );
    for (const line of scan.split(/\r?\n/)) {
      if (line.trim()) {
        keys.add(line.trim());
      }
    }
  }
  if (keys.size > 0) {
    execFileSync('docker', ['exec', REDIS_CONTAINER, 'redis-cli', '-n', REDIS_DB, 'DEL', ...keys], {
      stdio: ['ignore', 'ignore', 'inherit'],
    });
  }
}

const deleteSql = [
  'BEGIN;',
  'DELETE FROM brainid_app_cas_config WHERE app_id = ' + sqlString(FIXTURE.appId) + ' OR id_ = ' + sqlString(FIXTURE.configId) + ';',
  'DELETE FROM brainid_app WHERE id_ = ' + sqlString(FIXTURE.appId) + ' OR code_ = ' + sqlString(FIXTURE.appCode) + ';',
  'COMMIT;',
  '',
].join('\n');

if (cleanup) {
  runSql(deleteSql);
  clearCasRedisKeys();
  console.log('removed CAS E2E fixture ' + FIXTURE.appCode + ' and its CAS Redis keys');
  process.exit(0);
}

const serviceUrls = JSON.stringify([FIXTURE.serviceUrl, FIXTURE.targetService]);
const sql = [
  deleteSql,
  'BEGIN;',
  'INSERT INTO brainid_app (id_, name_, code_, client_id, client_secret, protocol_, type_, template_, icon_, init_login_type, init_login_url, authorization_type, is_configured, is_enabled, create_by, create_time, update_by, update_time, remark_, is_deleted, open_api_scopes, open_api_organization_ids) VALUES (' + [
    sqlString(FIXTURE.appId), sqlString(FIXTURE.appName), sqlString(FIXTURE.appCode),
    sqlString(FIXTURE.clientId), sqlString(FIXTURE.clientSecret), sqlString('CAS'), sqlString('standard'),
    sqlString('CAS'), 'NULL', 'NULL', 'NULL', sqlString('all_access'), 'true', 'true',
    sqlString('rt_cas_e2e'), 'CURRENT_TIMESTAMP', sqlString('rt_cas_e2e'), 'CURRENT_TIMESTAMP',
    sqlString('round13 cas e2e fixture'), 'false', 'NULL', 'NULL',
  ].join(', ') + ');',
  'INSERT INTO brainid_app_cas_config (id_, app_id, service_urls, ticket_time_to_live, pgt_time_to_live, create_by, create_time, update_by, update_time, remark_, is_deleted) VALUES (' + [
    sqlString(FIXTURE.configId), sqlString(FIXTURE.appId), sqlString(serviceUrls) + '::json',
    String(FIXTURE.ticketTtlSeconds * 1_000_000_000), String(FIXTURE.pgtTtlSeconds * 1_000_000_000),
    sqlString('rt_cas_e2e'), 'CURRENT_TIMESTAMP', sqlString('rt_cas_e2e'), 'CURRENT_TIMESTAMP',
    sqlString('round13 cas e2e fixture'), 'false',
  ].join(', ') + ');',
  'COMMIT;',
  '',
].join('\n');

runSql(sql);
clearCasRedisKeys();
console.log('seeded CAS E2E fixture app=' + FIXTURE.appCode + ' with services ' + FIXTURE.serviceUrl + ', ' + FIXTURE.targetService);
