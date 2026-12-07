import { fileURLToPath, URL } from 'node:url';

import react from '@vitejs/plugin-react';
import { loadEnv } from 'vite';
import { defineConfig } from 'vitest/config';

const appDir = fileURLToPath(new URL('.', import.meta.url));

function validateProductionEnv(env: Record<string, string>): void {
  const ucUrl = (env.VITE_UC_URL ?? '').trim();
  if (!ucUrl) {
    throw new Error(
      'VITE_UC_URL is required for a production build of the OAuth sign-in app. ' +
        'Set it to the user center origin so sign-ins without a redirect target can ' +
        'hand off to the user center, for example https://uc.example.com.'
    );
  }
  try {
    const parsed = new URL(ucUrl);
    const valid =
      (parsed.protocol === 'https:' || parsed.protocol === 'http:') &&
      parsed.pathname === '/' &&
      !parsed.search &&
      !parsed.hash;
    if (!valid) {
      throw new Error('not an origin');
    }
  } catch {
    throw new Error(
      'VITE_UC_URL must be an origin such as https://uc.example.com so the ' +
        '/login/callback handoff target can be built.'
    );
  }

  const raw = (env.VITE_ALLOWED_REDIRECT_ORIGINS ?? '').trim();
  const origins = raw
    .split(',')
    .map((origin) => origin.trim())
    .filter(Boolean);
  if (origins.length === 0) {
    throw new Error(
      'VITE_ALLOWED_REDIRECT_ORIGINS is required for a production build of the OAuth sign-in app. ' +
        'Set a comma-separated list of trusted redirect origins and include the management ' +
        'console origin, for example https://oauth.example.com,https://mgpt.example.com.'
    );
  }
  for (const origin of origins) {
    try {
      const parsed = new URL(origin);
      const valid =
        (parsed.protocol === 'https:' || parsed.protocol === 'http:') &&
        parsed.pathname === '/' &&
        !parsed.search &&
        !parsed.hash;
      if (!valid) {
        throw new Error('not an origin');
      }
    } catch {
      throw new Error(
        `VITE_ALLOWED_REDIRECT_ORIGINS contains an invalid entry "${origin}". ` +
          'Each entry must be an origin such as https://mgpt.example.com; include the ' +
          'management console origin so its /login/callback target is accepted.'
      );
    }
  }
}

export default defineConfig(({ command, mode }) => {
  if (command === 'build' && mode === 'production') {
    validateProductionEnv(loadEnv(mode, appDir, ''));
  }
  return {
    plugins: [react()],
    test: {
      environment: 'jsdom'
    },
    resolve: {
      alias: {
        '@brand-assets': fileURLToPath(new URL('../../../assets', import.meta.url))
      }
    },
    server: {
      port: 4200,
      fs: {
        allow: [fileURLToPath(new URL('../../..', import.meta.url))]
      },
      proxy: {
        '/apis': {
          target: process.env.VITE_API_PROXY_TARGET ?? 'http://localhost:9000',
          changeOrigin: true
        }
      }
    },
    build: {
      rollupOptions: {
        output: {
          manualChunks(id: string) {
            if (!id.includes('node_modules')) {
              return undefined;
            }
            if (/node_modules[\\/](?:react|react-dom|scheduler)[\\/]/.test(id)) {
              return 'vendor-react';
            }
            if (id.includes('node_modules/@tanstack/')) {
              return 'vendor-tanstack';
            }
            if (/node_modules[\\/](?:echarts|zrender)[\\/]/.test(id)) {
              return 'vendor-echarts';
            }
            if (id.includes('node_modules/gsap/') || id.includes('node_modules/@gsap/')) {
              return 'vendor-gsap';
            }
            if (id.includes('node_modules/@ui-sdk/')) {
              return 'vendor-ui-sdk';
            }
            if (
              id.includes('node_modules/qrcode/') ||
              id.includes('node_modules/dijkstrajs/') ||
              id.includes('node_modules/encode-utf8/') ||
              id.includes('node_modules/pngjs/')
            ) {
              return 'vendor-qrcode';
            }
            return undefined;
          }
        }
      }
    }
  };
});
