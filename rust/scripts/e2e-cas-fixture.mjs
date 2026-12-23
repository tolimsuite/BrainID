// Shared fixture definition for rust/scripts/e2e-cas-seed.mjs and e2e-cas-flow.mjs.
// The app row and CAS config are temporary: seed before the Java-vs-Rust run and remove
// them with the seed script's --cleanup flag afterwards. CAS uses no certificate.
const callbackPort = Number(process.env.BRAINID_E2E_CAS_CALLBACK_PORT || 18099);
const callbackOrigin = 'http://127.0.0.1:' + callbackPort;

export const FIXTURE = Object.freeze({
  appId: 'fd0f10a0-0000-4000-8000-0000000000c1',
  appCode: 'rt_cas_e2e_app',
  appName: 'RT CAS E2E App',
  clientId: 'rt_cas_e2e_client',
  clientSecret: 'rt_cas_e2e_secret',
  configId: 'rt_cas_e2e_config',
  callbackPort,
  serviceUrl: callbackOrigin + '/cas/service',
  targetService: callbackOrigin + '/cas/target',
  pgtCallbackUrl: callbackOrigin + '/cas/pgt-callback',
  ticketTtlSeconds: 60,
  pgtTtlSeconds: 28800,
});
