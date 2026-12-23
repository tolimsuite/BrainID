#!/usr/bin/env node
// Seeds or removes the temporary JWT and SAML fixtures used by e2e-jwt-flow.mjs.
//
// Usage:
//   node rust/scripts/e2e-jwt-seed.mjs            # upsert both apps, configs and certs
//   node rust/scripts/e2e-jwt-seed.mjs --cleanup  # delete the fixture rows and protocol Redis keys
//
// Keys/certificates are generated at seed time (never committed): a Node RSA-2048 PKCS8/SPKI
// pair for the JWT app and an openssl self-signed RSA-2048 certificate for the SAML app.
// Requires Docker access to the local PostgreSQL container. Override names with
// BRAINID_E2E_PG_CONTAINER, BRAINID_E2E_PG_USER, BRAINID_E2E_PG_DB,
// BRAINID_E2E_REDIS_CONTAINER, BRAINID_E2E_REDIS_DB.

import { execFileSync } from 'node:child_process';
import crypto from 'node:crypto';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { FIXTURE } from './e2e-jwt-fixture.mjs';

const PG_CONTAINER = process.env.BRAINID_E2E_PG_CONTAINER || 'brainid-local-middleware-postgres-1';
const PG_USER = process.env.BRAINID_E2E_PG_USER || 'brainid';
const PG_DB = process.env.BRAINID_E2E_PG_DB || 'brainid';
const REDIS_CONTAINER = process.env.BRAINID_E2E_REDIS_CONTAINER || 'brainid-local-middleware-redis-1';
const REDIS_DB = process.env.BRAINID_E2E_REDIS_DB || '9';
const cleanup = process.argv.includes('--cleanup');
const SP_KEY_FILE = process.env.BRAINID_E2E_SAML_SP_KEY || path.join(os.tmpdir(), 'brainid-saml-e2e-sp-key.pem');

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

function clearFixtureRedisKeys() {
  const keys = new Set();
  const patterns = [
    'brainid:protocol:jwt:*', 'protocol:jwt:*',
    'brainid:protocol:saml:*', 'protocol:saml:*',
    'brainidapp:basic::' + FIXTURE.jwt.appCode,
    'brainidapp:basic::' + FIXTURE.saml.appCode,
    'brainidapp:cert::*' + FIXTURE.jwt.appId + '*',
    'brainidapp:cert::*' + FIXTURE.saml.appId + '*',
    'brainidapp:jwt::*' + FIXTURE.jwt.appId + '*',
    'brainidapp:saml::*' + FIXTURE.saml.appId + '*',
  ];
  for (const pattern of patterns) {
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

const appIds = [FIXTURE.jwt.appId, FIXTURE.saml.appId].map(sqlString).join(', ');
const configIds = [FIXTURE.jwt.configId, FIXTURE.saml.configId].map(sqlString).join(', ');
const certIds = [FIXTURE.jwt.certId, FIXTURE.saml.certId].map(sqlString).join(', ');
const appCodes = [FIXTURE.jwt.appCode, FIXTURE.saml.appCode].map(sqlString).join(', ');
const deleteSql = [
  'BEGIN;',
  'DELETE FROM brainid_app_jwt_config WHERE app_id IN (' + appIds + ') OR id_ IN (' + configIds + ');',
  'DELETE FROM brainid_app_saml_config WHERE app_id IN (' + appIds + ') OR id_ IN (' + configIds + ');',
  'DELETE FROM brainid_app_cert WHERE app_id IN (' + appIds + ') OR id_ IN (' + certIds + ');',
  'DELETE FROM brainid_app WHERE id_ IN (' + appIds + ') OR code_ IN (' + appCodes + ');',
  'COMMIT;',
  '',
].join('\n');

if (cleanup) {
  runSql(deleteSql);
  clearFixtureRedisKeys();
  fs.rmSync(SP_KEY_FILE, { force: true });
  console.log('removed JWT/SAML E2E fixtures ' + FIXTURE.jwt.appCode + ', ' + FIXTURE.saml.appCode + ' and their protocol Redis keys');
  process.exit(0);
}

function appInsert(spec, protocol, template, remark) {
  return 'INSERT INTO brainid_app (id_, name_, code_, client_id, client_secret, protocol_, type_, template_, icon_, init_login_type, init_login_url, authorization_type, is_configured, is_enabled, create_by, create_time, update_by, update_time, remark_, is_deleted, open_api_scopes, open_api_organization_ids) VALUES (' + [
    sqlString(spec.appId), sqlString(spec.appName), sqlString(spec.appCode),
    sqlString(spec.clientId), sqlString(spec.clientSecret), sqlString(protocol), sqlString('standard'),
    sqlString(template), 'NULL', 'NULL', 'NULL', sqlString('all_access'), 'true', 'true',
    sqlString('rt_jwt_e2e'), 'CURRENT_TIMESTAMP', sqlString('rt_jwt_e2e'), 'CURRENT_TIMESTAMP',
    sqlString(remark), 'false', 'NULL', 'NULL',
  ].join(', ') + ');';
}

const { privateKey: jwtPrivateKey, publicKey: jwtPublicKey } = crypto.generateKeyPairSync('rsa', {
  modulusLength: 2048,
  publicKeyEncoding: { type: 'spki', format: 'pem' },
  privateKeyEncoding: { type: 'pkcs8', format: 'pem' },
});
if (jwtPrivateKey.includes('$e2e$') || jwtPublicKey.includes('$e2e$')) {
  throw new Error('unexpected PEM content');
}

let samlPrivateKey;
let samlCertificate;
let samlSpPrivateKey;
let samlSpCertificate;
const opensslDir = fs.mkdtempSync(path.join(os.tmpdir(), 'brainid-saml-e2e-'));
try {
  const keyPath = path.join(opensslDir, 'key.pem');
  const certPath = path.join(opensslDir, 'cert.pem');
  const spKeyPath = path.join(opensslDir, 'sp-key.pem');
  const spCertPath = path.join(opensslDir, 'sp-cert.pem');
  execFileSync('openssl', [
    'req', '-x509', '-newkey', 'rsa:2048', '-nodes', '-sha256', '-days', '30',
    '-keyout', keyPath, '-out', certPath, '-subj', '/CN=rt-saml-e2e-idp',
  ], { stdio: ['ignore', 'ignore', 'pipe'] });
  samlPrivateKey = fs.readFileSync(keyPath, 'utf8');
  samlCertificate = fs.readFileSync(certPath, 'utf8');
  execFileSync('openssl', [
    'req', '-x509', '-newkey', 'rsa:2048', '-nodes', '-sha256', '-days', '30',
    '-keyout', spKeyPath, '-out', spCertPath, '-subj', '/CN=rt-saml-e2e-sp',
  ], { stdio: ['ignore', 'ignore', 'pipe'] });
  samlSpPrivateKey = fs.readFileSync(spKeyPath, 'utf8');
  samlSpCertificate = fs.readFileSync(spCertPath, 'utf8');
} finally {
  fs.rmSync(opensslDir, { recursive: true, force: true });
}
const samlPublicKey = crypto.createPublicKey(samlPrivateKey).export({ type: 'spki', format: 'pem' });

const sql = [
  deleteSql,
  'BEGIN;',
  appInsert(FIXTURE.jwt, 'JWT', 'JWT', 'round14 jwt e2e fixture'),
  appInsert(FIXTURE.saml, 'SAML', 'SAML', 'round14 saml e2e fixture'),
  'INSERT INTO brainid_app_jwt_config (id_, app_id, redirect_url, target_link_url, binding_type, id_token_subject_type, id_token_time_to_live, create_by, create_time, update_by, update_time, remark_, is_deleted, post_logout_redirect_uri) VALUES (' + [
    sqlString(FIXTURE.jwt.configId), sqlString(FIXTURE.jwt.appId),
    sqlString(FIXTURE.jwt.redirectUrl), sqlString(FIXTURE.jwt.targetLinkUrl),
    sqlString(FIXTURE.jwt.bindingType), sqlString(FIXTURE.jwt.subjectType),
    String(FIXTURE.jwt.ttlSeconds * 1_000_000_000),
    sqlString('rt_jwt_e2e'), 'CURRENT_TIMESTAMP', sqlString('rt_jwt_e2e'), 'CURRENT_TIMESTAMP',
    sqlString('round14 jwt e2e fixture'), 'false', sqlString(FIXTURE.jwt.postLogoutRedirectUri),
  ].join(', ') + ');',
  'INSERT INTO brainid_app_saml_config (id_, app_id, sp_entity_id, acs_url, name_id_format, name_id_value_type, assertion_time_to_live, sign_assertion, create_by, create_time, update_by, update_time, remark_, is_deleted, slo_url, sp_signing_certificate, require_signed_requests, encrypt_assertion, sp_encryption_certificate) VALUES (' + [
    sqlString(FIXTURE.saml.configId), sqlString(FIXTURE.saml.appId),
    sqlString(FIXTURE.saml.spEntityId), sqlString(FIXTURE.saml.acsUrl),
    'NULL', 'NULL',
    String(FIXTURE.saml.ttlSeconds * 1_000_000_000),
    FIXTURE.saml.signAssertion ? 'true' : 'false',
    sqlString('rt_jwt_e2e'), 'CURRENT_TIMESTAMP', sqlString('rt_jwt_e2e'), 'CURRENT_TIMESTAMP',
    sqlString('round14 saml e2e fixture'), 'false', sqlString(FIXTURE.saml.sloUrl),
    sqlString(samlSpCertificate), 'false', 'false', 'NULL',
  ].join(', ') + ');',
  'INSERT INTO brainid_app_cert (id_, app_id, sign_algo, key_long, private_key, public_key, cert_, using_type, create_by, create_time, update_by, update_time, is_deleted) VALUES (' + [
    sqlString(FIXTURE.jwt.certId), sqlString(FIXTURE.jwt.appId), sqlString('SHA256WITHRSA'), '2048',
    sqlString(jwtPrivateKey), sqlString(jwtPublicKey), 'NULL', sqlString('jwt_encrypt'),
    sqlString('rt_jwt_e2e'), 'CURRENT_TIMESTAMP', sqlString('rt_jwt_e2e'), 'CURRENT_TIMESTAMP', 'false',
  ].join(', ') + ');',
  'INSERT INTO brainid_app_cert (id_, app_id, sign_algo, key_long, private_key, public_key, cert_, using_type, create_by, create_time, update_by, update_time, is_deleted) VALUES (' + [
    sqlString(FIXTURE.saml.certId), sqlString(FIXTURE.saml.appId), sqlString('SHA256WITHRSA'), '2048',
    sqlString(samlPrivateKey), sqlString(samlPublicKey), sqlString(samlCertificate), sqlString('saml_signing'),
    sqlString('rt_jwt_e2e'), 'CURRENT_TIMESTAMP', sqlString('rt_jwt_e2e'), 'CURRENT_TIMESTAMP', 'false',
  ].join(', ') + ');',
  'COMMIT;',
  '',
].join('\n');

runSql(sql);
clearFixtureRedisKeys();
fs.writeFileSync(SP_KEY_FILE, samlSpPrivateKey, { mode: 0o600 });
console.log('seeded JWT/SAML E2E fixtures app=' + FIXTURE.jwt.appCode + ', ' + FIXTURE.saml.appCode);
