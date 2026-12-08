import { createI18n } from "@brainid/share-i18n";

import { enUS } from "./messages/en-US";
import { zhCN } from "./messages/zh-CN";

export const i18n = createI18n({
  defaultLocale: "en-US",
  fallbackLocale: "zh-CN",
  messages: {
    "en-US": enUS,
    "zh-CN": zhCN
  }
});