import { generateKeyPairSync } from 'node:crypto';
import { mkdirSync, writeFileSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const target = process.argv[2]
  ? resolve(process.argv[2])
  : resolve(here, '..', 'secrets', 'oauth-jwks.json');

mkdirSync(dirname(target), { recursive: true });

const { privateKey } = generateKeyPairSync('rsa', { modulusLength: 3072 });
const jwk = privateKey.export({ format: 'jwk' });
const keySet = {
  keys: [
    {
      ...jwk,
      kid: 'brainid_rsa',
      alg: 'RS256',
      use: 'sig'
    }
  ]
};

writeFileSync(target, JSON.stringify(keySet, null, 2), { mode: 0o600 });
console.log(target);