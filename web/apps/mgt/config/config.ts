import { defineConfig } from '@umijs/max';

import routes from './routes';

const API_PROXY_TARGET = process.env.BRAINID_MGT_API_PROXY_TARGET ?? 'http://localhost:9000';

export default defineConfig({
  favicons: ['/ui-assets/BrainID.svg'],
  title: 'BrainID Console',
  hash: true,
  esbuildMinifyIIFE: true,
  // Workspace packages are consumed as source; MFSU's dependency cache goes stale on their edits.
  mfsu: false,
  antd: {},
  routes,
  proxy: {
    '/apis': {
      target: API_PROXY_TARGET,
      changeOrigin: true
    },
    '/oauth2': {
      target: API_PROXY_TARGET,
      changeOrigin: true
    },
    '/login/oauth2': {
      target: API_PROXY_TARGET,
      changeOrigin: true
    },
    '/logout': {
      target: API_PROXY_TARGET,
      changeOrigin: true
    }
  },
  npmClient: 'npm'
});
