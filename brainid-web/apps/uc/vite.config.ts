import { fileURLToPath, URL } from 'node:url';

import react from '@vitejs/plugin-react';
import { loadEnv } from 'vite';
import { defineConfig } from 'vitest/config';

const appDir = fileURLToPath(new URL('.', import.meta.url));

function requireHttpUrl(name: string, value: string): void {
  try {
    const parsed = new URL(value);
    if (parsed.protocol !== 'https:' && parsed.protocol !== 'http:') {
      throw new Error('unsupported protocol');
    }
  } catch {
    throw new Error(
      `${name} must be an absolute http(s) URL, for example https://uc.example.com.`
    );
  }
}

function validateProductionEnv(env: Record<string, string>): void {
  const loginUrl = (env.VITE_OAUTH_LOGIN_URL ?? '').trim();
  if (!loginUrl) {
    throw new Error(
      'VITE_OAUTH_LOGIN_URL is required for a production build of the user center. ' +
        'Set it to the absolute OAuth login URL, for example https://oauth.example.com/login.'
    );
  }
  requireHttpUrl('VITE_OAUTH_LOGIN_URL', loginUrl);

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
      port: 4202,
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
