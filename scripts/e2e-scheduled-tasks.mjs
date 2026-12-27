#!/usr/bin/env node
import { execFileSync, spawn } from 'node:child_process';
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const ROOT = fileURLToPath(new URL('..', import.meta.url));
const DB_CONTAINER = process.env.BRAINID_E2E_SCHEDULED_POSTGRES_CONTAINER || 'brainid-local-middleware-postgres-1';
const REDIS_CONTAINER = process.env.BRAINID_E2E_SCHEDULED_REDIS_CONTAINER || 'brainid-local-middleware-redis-1';
const REDIS_DB = String(process.env.BRAINID_E2E_SCHEDULED_REDIS_DB || '13');
const PORT = String(process.env.BRAINID_E2E_SCHEDULED_PORT || '1996');
const BIN = process.env.BRAINID_E2E_SCHEDULED_BIN || path.join(ROOT, 'target/debug/brainid-auth');
const DEBUG = Boolean(process.env.BRAINID_E2E_SCHEDULED_DEBUG);

const UNLOCK_ID = 'fd0f10a0-0000-4000-8000-0000000000d1';
const EXPIRE_ID = 'fd0f10a0-0000-4000-8000-0000000000d2';
const PASSWORD_LOCK_ID = 'fd0f10a0-0000-4000-8000-0000000000d3';
const PASSWORD_WARN_ID = 'fd0f10a0-0000-4000-8000-0000000000d4';
const SCHEMA = 'gap3_sched_e2e';

function psqlWithOptions(sql, dockerOptions) {
  return execFileSync('docker', ['exec', '-i', ...dockerOptions, DB_CONTAINER, 'psql', '-U', 'brainid', '-d', 'brainid', '-v', 'ON_ERROR_STOP=1', '-At', '-F', '|'], { input: sql, encoding: 'utf8' }).trim();
}
function psqlAdmin(sql) {
  return psqlWithOptions(sql, []);
}
function psql(sql) {
  return psqlWithOptions(sql, ['-e', 'PGOPTIONS=-c search_path=' + SCHEMA + ',public']);
}
function setupSchema() {
  psqlAdmin('DROP SCHEMA IF EXISTS ' + SCHEMA + ' CASCADE;');
  psqlAdmin('CREATE SCHEMA ' + SCHEMA + ';');
  psqlAdmin('CREATE TABLE ' + SCHEMA + '.brainid_user (LIKE public.brainid_user INCLUDING ALL);');
  psqlAdmin('ALTER TABLE ' + SCHEMA + '.brainid_user ALTER COLUMN status_ TYPE varchar(64);');
  psqlAdmin('CREATE TABLE ' + SCHEMA + '.brainid_setting (LIKE public.brainid_setting INCLUDING ALL);');
  psqlAdmin('INSERT INTO ' + SCHEMA + '.brainid_setting SELECT * FROM public.brainid_setting;');
  psqlAdmin('CREATE TABLE ' + SCHEMA + '.brainid_changelog_table (LIKE public.brainid_changelog_table INCLUDING ALL);');
  psqlAdmin('INSERT INTO ' + SCHEMA + '.brainid_changelog_table SELECT * FROM public.brainid_changelog_table;');
}
function dropSchema() {
  psqlAdmin('DROP SCHEMA IF EXISTS ' + SCHEMA + ' CASCADE;');
}
function withSearchPath(url) {
  const separator = url.includes('?') ? '&' : '?'; // eslint-disable-line
  return url + separator + 'options=' + encodeURIComponent('-c search_path=' + SCHEMA + ',public');
}
function scalar(sql) {
  const out = psql(sql);
  if (!out) return null;
  return out.split('\n')[0].split('|')[0];
}
function redis(...args) {
  return execFileSync('docker', ['exec', REDIS_CONTAINER, 'redis-cli', '-n', REDIS_DB, '--raw', ...args], { encoding: 'utf8' }).trim();
}
function sq(value) { return '$$' + value + '$$'; }
function wait(ms) { return new Promise((resolve) => setTimeout(resolve, ms)); }
async function waitFor(name, predicate, timeoutMs, intervalMs) {
  const deadline = Date.now() + (timeoutMs || 30000);
  while (Date.now() < deadline) {
    const value = await predicate();
    if (value) return value;
    await wait(intervalMs || 250);
  }
  throw new Error('timeout waiting for ' + name);
}
function check(name, condition, detail) {
  if (!condition) throw new Error('check failed: ' + name + (detail === undefined ? '' : ' :: ' + detail));
  console.log('  ok - ' + name);
}

const LOCK_TYPES = [
  'brainid_auth::tasks::user_unlock',
  'brainid_auth::tasks::user_expire_lock',
  'brainid_auth::tasks::password_expire_lock',
  'brainid_auth::tasks::password_expire_warn',
];
function lockKey(type, method) {
  const suffix = crypto.createHash('sha256').update(type + '#' + method + '[]').digest('hex');
  return 'brainid:lock:keys' + suffix;
}

function cleanupLocks() {
  for (const type of LOCK_TYPES) redis('DEL', lockKey(type, 'execute'));
}

function readMessage(key) {
  const bundle = fs.readFileSync(path.join(ROOT, 'crates/brainid-communal/assets/i18n/zh-CN/main.flt'), 'utf8');
  const id = key.replaceAll('.', '-');
  for (const line of bundle.split(/\r?\n/)) {
    if (!line.startsWith(id + ' = ')) continue;
    return line.slice(id.length + 3);
  }
  throw new Error('missing i18n key ' + key);
}

function settingNumber(name, fallback) {
  const value = scalar('SELECT value_ FROM brainid_setting WHERE name_ = ' + sq(name) + ' AND COALESCE(is_deleted, false) = false ORDER BY update_time DESC NULLS LAST LIMIT 1');
  return value ? Number(value) : fallback;
}

let unlockMinutes;
let validDays;
let warnDays;

function seed() {
  const columns = 'id_, username_, password_, data_origin, create_by, create_time, update_by, update_time, lock_expired_time, user_type, status_, expire_date, last_update_password_time, is_deleted';
  const insert = (id, username, status, expireDate, lastPassword, updateTime, lockExpiredTime) => [
    'INSERT INTO brainid_user (' + columns + ') VALUES (',
    [sq(id), sq(username), "''", "'gap3_e2e'", "'gap3_e2e'", 'now()', "'gap3_e2e'", updateTime, lockExpiredTime, "'user'", sq(status), expireDate, lastPassword, 'false'].join(', '),
    ');',
  ].join(' ');
  const sql = [
    insert(UNLOCK_ID, 'gap3_sched_unlock', 'locked', 'NULL', 'NULL', 'now() - make_interval(mins => ' + (unlockMinutes + 1) + ')', 'now() - make_interval(mins => 1)'),
    insert(EXPIRE_ID, 'gap3_sched_expire', 'enabled', 'CURRENT_DATE - 1', 'NULL', 'now()', 'NULL'),
    insert(PASSWORD_LOCK_ID, 'gap3_sched_password_lock', 'expired_locked', 'NULL', 'now() - make_interval(days => ' + (validDays + 1) + ')', 'now()', 'NULL'),
    insert(PASSWORD_WARN_ID, 'gap3_sched_password_warn', 'enabled', 'NULL', 'now() - make_interval(days => ' + (warnDays + 1) + ')', 'now()', 'NULL'),
  ].join(' ');
  psql(sql);
}

function statusOf(id) {
  return scalar('SELECT status_ FROM brainid_user WHERE id_ = ' + sq(id) + ';');
}

let child = null;
let logs = '';

async function main() {
  if (!fs.existsSync(BIN)) throw new Error('brainid-auth binary missing: ' + BIN);
  cleanupLocks();
  setupSchema();
  unlockMinutes = settingNumber('security.defense_strategy.auto_unlock_time', 3);
  validDays = settingNumber('password.policy.password_valid_days', 120);
  warnDays = settingNumber('password.policy.password_valid_warn_before_days', 7);
  seed();
  const unlockKey = lockKey(LOCK_TYPES[0], 'execute');
  redis('SET', unlockKey, 'gap3-e2e-foreign-holder', 'PX', '300000');
  console.log('started isolated schema fixtures (status_ widened to varchar(64)); holding the UserUnlockTask lock');
  const env = { ...process.env };
  for (const name of Object.keys(env)) {
    if (/^BRAINID_RABBITMQ_/i.test(name)) delete env[name];
  }
  Object.assign(env, {
    PORT,
    BRAINID_SCHEDULER_ENABLED: 'true',
    BRAINID_SCHEDULER_CRON_OVERRIDE: '* * * * * *',
    BRAINID_REDIS_DATABASE: REDIS_DB,
    BRAINID_REDIS_HOST: process.env.BRAINID_REDIS_HOST || 'localhost',
    BRAINID_REDIS_PORT: process.env.BRAINID_REDIS_PORT || '6379',
    BRAINID_DATASOURCE_URL: withSearchPath(process.env.BRAINID_DATASOURCE_URL || 'jdbc:postgresql://localhost:5432/brainid'),
    BRAINID_DATASOURCE_USERNAME: process.env.BRAINID_DATASOURCE_USERNAME || 'brainid',
    BRAINID_DATASOURCE_PASSWORD: process.env.BRAINID_DATASOURCE_PASSWORD || 'brainid',
  });
  child = spawn(BIN, [], { cwd: ROOT, env, stdio: ['ignore', 'pipe', 'pipe'] });
  child.stdout.on('data', (chunk) => { logs += chunk.toString(); });
  child.stderr.on('data', (chunk) => { logs += chunk.toString(); });
  child.on('exit', (code, signal) => {
    if (DEBUG) console.log('brainid-auth exited', code, signal);
  });
  await waitFor('UserExpireLockTask to lock the expired user', () => statusOf(EXPIRE_ID) === 'expired_locked', 20000);
  check('UserExpireLockTask changed enabled -> expired_locked', true);
  await waitFor('PasswordExpireLockTask to lock the expired password user', () => statusOf(PASSWORD_LOCK_ID) === 'password_expired_locked', 20000);
  check('PasswordExpireLockTask changed expired_locked -> password_expired_locked', true);
  await wait(1500);
  check('UserUnlockTask skipped while a foreign Redis lock holder exists', statusOf(UNLOCK_ID) === 'locked', 'status=' + statusOf(UNLOCK_ID));
  check('PasswordExpireWarnTask ran for the seeded warn user', logs.includes(readMessage('log.core.task.password_expire_warn.started')) && logs.includes(readMessage('log.core.task.password_expire_warn.finished')));
  redis('DEL', unlockKey);
  await waitFor('UserUnlockTask to unlock the user after the lock is released', () => statusOf(UNLOCK_ID) === 'enabled', 20000);
  check('UserUnlockTask changed locked -> enabled after lock release', true);
  await waitFor('the UserUnlockTask lock to be released', () => redis('EXISTS', unlockKey) === '0', 5000);
  check('UserUnlockTask released its Redis lock', true);
  for (const [key, label] of [
    ['log.core.task.user_unlock.started', 'user unlock started'],
    ['log.core.task.user_unlock.finished', 'user unlock finished'],
    ['log.core.task.user_expire_lock.started', 'user expire lock started'],
    ['log.core.task.user_expire_lock.finished', 'user expire lock finished'],
    ['log.core.task.password_expire_lock.started', 'password expire lock started'],
    ['log.core.task.password_expire_lock.finished', 'password expire lock finished'],
    ['log.core.task.password_expire_warn.started', 'password expire warn started'],
    ['log.core.task.password_expire_warn.finished', 'password expire warn finished'],
  ]) {
    await waitFor('task log ' + label, () => logs.includes(readMessage(key)), 5000);
    check('task log contains ' + label, true);
  }
  const failurePrefix = readMessage('log.core.task.scheduled.failed').split('{ $arg0 }')[0];
  await wait(300);
  check('no scheduled task failed', !logs.includes(failurePrefix));
  console.log('all scheduled task E2E checks passed');
}

try {
  await main();
} catch (error) {
  console.error('FAILED: ' + error.message);
  if (DEBUG) console.error(logs);
  process.exitCode = 1;
} finally {
  if (child) {
    child.kill('SIGTERM');
    await Promise.race([
      new Promise((resolve) => child.once('exit', resolve)),
      wait(3000),
    ]);
    if (child.exitCode === null) child.kill('SIGKILL');
  }
  try {
    cleanupLocks();
    dropSchema();
  } catch (error) { console.error('cleanup failed: ' + error.message); }
  if (DEBUG && logs) console.error(logs);
}
