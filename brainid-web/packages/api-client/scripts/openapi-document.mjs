import { readFileSync } from 'node:fs';

const version = readFileSync(new URL('../../../../VERSIONS', import.meta.url), 'utf8').trim();
console.log(`../../../api-docs/openapi/v3_0/apis_api_${version}.json`);
