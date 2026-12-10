import { defineConfig } from '@umijs/max';

import routes from './routes';

const API_PROXY_TARGET = process.env.BRAINID_API_PROXY_TARGET ?? 'http://localhost:9000';

export default defineConfig({
  title: 'BrainID Portal',
  hash: true,
  esbuildMinifyIIFE: true,
  antd: {},
  routes,
  proxy: {
    '/apis': {
      target: API_PROXY_TARGET,
      changeOrigin: true
    }
  },
  npmClient: 'npm'
});
