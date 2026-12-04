import { execFileSync } from 'node:child_process';
import { readFile, rm } from 'node:fs/promises';
import { createRequire } from 'node:module';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

import tailwindcss from '@tailwindcss/postcss';
import postcss from 'postcss';
import postcssImport from 'postcss-import';

const packageRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const source = path.join(packageRoot, 'src/styles/globals.scss');
const compiled = path.join(packageRoot, 'src/styles/.styles-check.css');
const tailwindDir = `node_modules${path.sep}tailwindcss${path.sep}`;
const require = createRequire(import.meta.url);

function resolveImport(id) {
  try {
    return require.resolve(id);
  } catch {
    return id;
  }
}

try {
  execFileSync('npx', ['sass', '--no-source-map', source, compiled], {
    cwd: packageRoot,
    stdio: 'inherit'
  });

  const input = await readFile(compiled, 'utf8');
  const canary = `\n@source inline("ease-standard duration-[var(--motion-duration-fast)] fade-in-0");\n`;
  const result = await postcss([
    postcssImport({ filter: (id) => !id.includes(tailwindDir), resolve: resolveImport }),
    tailwindcss()
  ]).process(input + canary, { from: compiled });

  const markers = [
    '.ease-standard',
    '.animate-pulse',
    '.bg-primary',
    'duration-\\[var\\(--motion-duration-fast\\)\\]',
    '--tw-enter-opacity',
    '--motion-duration-fast: 120ms',
    'Raleway Variable'
  ];

  for (const marker of markers) {
    if (!result.css.includes(marker)) {
      throw new Error(`Generated styles are missing ${marker}`);
    }
  }
} finally {
  await rm(compiled, { force: true });
}
