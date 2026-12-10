import { createI18n } from '@brainid/site-i18n';
import { siteUiLocales } from '@brainid/site-ui';

import enUS from './en-US/en-US';
import zhCN from './zh-CN/zh-CN';

export const i18n = createI18n({
  defaultLocale: 'zh-CN',
  fallbackLocale: 'en-US',
  messages: {
    'zh-CN': { ...siteUiLocales['zh-CN'], ...zhCN },
    'en-US': { ...siteUiLocales['en-US'], ...enUS }
  }
});
