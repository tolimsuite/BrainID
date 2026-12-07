import { fileURLToPath, URL } from 'node:url';

import react from '@vitejs/plugin-react';
import { defineConfig, loadEnv } from 'vite';

const appDir = fileURLToPath(new URL('.', import.meta.url));

function validateProductionEnv(env: Record<string, string>): void {
  const loginUrl = (env.VITE_OAUTH_LOGIN_URL ?? '').trim();
  if (!loginUrl) {
    throw new Error(
      'VITE_OAUTH_LOGIN_URL is required for a production build of the management console. ' +
        'Set it to the absolute OAuth login URL, for example https://oauth.example.com/login.'
    );
  }
  try {
    const parsed = new URL(loginUrl);
    if (parsed.protocol !== 'https:' && parsed.protocol !== 'http:') {
      throw new Error('unsupported protocol');
    }
  } catch {
    throw new Error(
      'VITE_OAUTH_LOGIN_URL must be an absolute http(s) URL, for example https://oauth.example.com/login.'
    );
  }

  const ucUrl = (env.VITE_UC_URL ?? '').trim();
  if (!ucUrl) {
    throw new Error(
      'VITE_UC_URL is required for a production build of the management console. ' +
        'Set it to the user center URL, for example https://uc.example.com.'
    );
  }
  try {
    const parsed = new URL(ucUrl);
    if (parsed.protocol !== 'https:' && parsed.protocol !== 'http:') {
      throw new Error('unsupported protocol');
    }
  } catch {
    throw new Error(
      'VITE_UC_URL must be an absolute http(s) URL, for example https://uc.example.com.'
    );
  }
}

export default defineConfig(({ command, mode }) => {
  if (command === 'build' && mode === 'production') {
    validateProductionEnv(loadEnv(mode, appDir, ''));
  }
  return {
    plugins: [react()],
    resolve: {
      alias: {
        '@brand-assets': fileURLToPath(new URL('../../../assets', import.meta.url))
      }
    },
    server: {
      port: 4201,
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
            return undefined;
          }
        }
      }
    }
  };
});
