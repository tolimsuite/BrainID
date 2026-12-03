import { execFileSync } from 'node:child_process';
import { readFile, rm } from 'node:fs/promises';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

import tailwindcss from '@tailwindcss/postcss';
import postcss from 'postcss';
import postcssImport from 'postcss-import';

const packageRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const source = path.join(packageRoot, 'src/styles/globals.scss');
const compiled = path.join(packageRoot, 'src/styles/.styles-check.css');
const tailwindDir = `node_modules${path.sep}tailwindcss${path.sep}`;

try {
  execFileSync('npx', ['sass', '--no-source-map', source, compiled], {
    cwd: packageRoot,
    stdio: 'inherit'
  });

  const input = await readFile(compiled, 'utf8');
  const result = await postcss([
    postcssImport({ filter: (id) => !id.includes(tailwindDir) }),
    tailwindcss()
  ]).process(input, { from: compiled });

  const markers = [
    '.ease-standard',
    '.animate-pulse',
    'duration-\\[var\\(--motion-duration-fast\\)\\]',
    '--tw-enter-opacity'
  ];

  for (const marker of markers) {
    if (!result.css.includes(marker)) {
      throw new Error(`Generated styles are missing ${marker}`);
    }
  }
} finally {
  await rm(compiled, { force: true });
}
