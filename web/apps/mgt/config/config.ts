import { defineConfig } from '@umijs/max';

import { BrainIdObfuscatorPlugin } from '../../../config/obfuscation';
import routes from './routes';

const API_PROXY_TARGET = process.env.BRAINID_MGT_API_PROXY_TARGET ?? 'http://localhost:9000';

export default defineConfig({
  favicons: ['/ui-assets/BrainID.svg'],
  title: 'BrainID Admin Console',
  hash: true,
  esbuildMinifyIIFE: true,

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
  chainWebpack(memo, { env, webpack }) {
    if (env === 'production' && process.env.BRAINID_OBFUSCATION !== 'false') {
      memo.plugin('brainid-obfuscator').use(BrainIdObfuscatorPlugin, [webpack, 'mgt']);
    }
  },
  npmClient: 'npm'
});
