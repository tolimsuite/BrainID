import { existsSync, readFileSync, readdirSync, statSync, writeFileSync } from 'node:fs';
import { dirname, join, relative } from 'node:path';
import { fileURLToPath } from 'node:url';

const checkOnly = process.argv.includes('--check');
const webRoot = fileURLToPath(new URL('../', import.meta.url));
const repositoryRoot = dirname(webRoot);
const version = readFileSync(join(repositoryRoot, 'VERSIONS'), 'utf8').trim();

if (!/^\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?(?:\+[0-9A-Za-z.-]+)?$/.test(version)) {
  throw new Error(`VERSIONS does not contain a valid semantic version: ${version}`);
}

const requiredNodeMajor = '24';
const dockerfile = readFileSync(join(repositoryRoot, 'Dockerfile'), 'utf8');
const nodeImage = dockerfile.match(/^ARG NODE_IMAGE=node:(\d+)-alpine(?:@sha256:[0-9a-f]{64})?$/m);
if (!nodeImage || nodeImage[1] !== requiredNodeMajor) {
  throw new Error(`Dockerfile NODE_IMAGE must use node:${requiredNodeMajor}-alpine`);
}
const ciWorkflow = readFileSync(join(repositoryRoot, '.github/workflows/ci.yml'), 'utf8');
const ciNodeMajors = [...ciWorkflow.matchAll(/node-version:\s*['"]?(\d+)/g)].map((match) => match[1]);
if (ciNodeMajors.length === 0 || ciNodeMajors.some((major) => major !== requiredNodeMajor)) {
  throw new Error(`CI node-version settings must all use Node.js ${requiredNodeMajor}`);
}
for (const file of ['README.md', 'README.zh-CN.md', 'AGENTS.md']) {
  const nodeMajors = [...readFileSync(join(repositoryRoot, file), 'utf8').matchAll(/Node\.js\s+(\d+)/g)].map((match) => match[1]);
  if (nodeMajors.length === 0 || nodeMajors.some((major) => major !== requiredNodeMajor)) {
    throw new Error(`${file} must document Node.js ${requiredNodeMajor} consistently`);
  }
}
const routeCoverage = readFileSync(join(repositoryRoot, 'scripts/route-coverage.py'), 'utf8');
if (!routeCoverage.includes('VERSIONS') || /apis_api_\d/.test(routeCoverage)) {
  throw new Error('scripts/route-coverage.py must derive its OpenAPI document from VERSIONS');
}
const specFile = join(repositoryRoot, 'api-docs/openapi/v3_0', `apis_api_${version}.json`);
if (!existsSync(specFile)) {
  throw new Error(`OpenAPI contract for ${version} is missing: ${relative(repositoryRoot, specFile)}`);
}

const dependencyFields = [
  'dependencies',
  'devDependencies',
  'peerDependencies',
  'optionalDependencies'
];
const drift = [];

function readJson(file) {
  return JSON.parse(readFileSync(file, 'utf8'));
}

function writeJson(file, value) {
  const desired = `${JSON.stringify(value, null, 2)}\n`;
  const current = existsSync(file) ? readFileSync(file, 'utf8') : '';
  if (current === desired) {
    return;
  }
  drift.push(relative(repositoryRoot, file));
  if (!checkOnly) {
    writeFileSync(file, desired);
  }
}

function updateInternalDependencies(packageJson) {
  for (const field of dependencyFields) {
    const dependencies = packageJson[field];
    if (!dependencies) {
      continue;
    }
    for (const name of Object.keys(dependencies)) {
      if (name.startsWith('@brainid/')) {
        dependencies[name] = version;
      }
    }
  }
}

function expandWorkspace(pattern) {
  if (!pattern.endsWith('/*')) {
    return [pattern];
  }
  const parent = pattern.slice(0, -2);
  return readdirSync(join(webRoot, parent), { withFileTypes: true })
    .filter((entry) => entry.isDirectory())
    .map((entry) => `${parent}/${entry.name}`)
    .filter((directory) => {
      const packageFile = join(webRoot, directory, 'package.json');
      return existsSync(packageFile) && statSync(packageFile).isFile();
    });
}

const rootPackageFile = join(webRoot, 'package.json');
const rootPackage = readJson(rootPackageFile);
const workspaceDirectories = rootPackage.workspaces.flatMap(expandWorkspace);
const workspaceFiles = workspaceDirectories.map((directory) =>
  join(webRoot, directory, 'package.json')
);

for (const file of workspaceFiles) {
  const packageJson = readJson(file);
  packageJson.version = version;
  updateInternalDependencies(packageJson);
  writeJson(file, packageJson);
}

rootPackage.version = version;
updateInternalDependencies(rootPackage);
writeJson(rootPackageFile, rootPackage);

const lockFile = join(webRoot, 'bun.lock');
const lock = Bun.JSONC.parse(readFileSync(lockFile, 'utf8'));
const before = JSON.stringify(lock);
for (const directory of workspaceDirectories) {
  const entry = lock.workspaces?.[directory];
  if (entry) {
    entry.version = version;
    updateInternalDependencies(entry);
  }
}
if (JSON.stringify(lock) !== before) {
  drift.push(relative(repositoryRoot, lockFile));
  if (!checkOnly) {
    writeFileSync(lockFile, `${JSON.stringify(lock, null, 2)}\n`);
  }
}

const generatedVersionFile = join(webRoot, 'packages/site-ui/src/version.ts');
const generatedVersion = `export const APP_VERSION = '${version}';\n`;
const currentGeneratedVersion = existsSync(generatedVersionFile)
  ? readFileSync(generatedVersionFile, 'utf8')
  : '';
if (currentGeneratedVersion !== generatedVersion) {
  drift.push(relative(repositoryRoot, generatedVersionFile));
  if (!checkOnly) {
    writeFileSync(generatedVersionFile, generatedVersion);
  }
}

if (drift.length > 0) {
  if (checkOnly) {
    console.error(`Version drift detected for ${version}:`);
    for (const file of drift) {
      console.error(`- ${file}`);
    }
    console.error('Run bun run version:sync to update the version-bearing files.');
    process.exitCode = 1;
  } else {
    console.log(`Synchronized version ${version} in ${drift.length} files.`);
  }
} else {
  console.log(`Version ${version} is already synchronized.`);
}
