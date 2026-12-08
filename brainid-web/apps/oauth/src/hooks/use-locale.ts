import { useSyncExternalStore } from "react";

import { i18n } from "../i18n";

export function useLocale(): string {
  return useSyncExternalStore(
    (listener) => i18n.onLocaleChange(listener),
    () => i18n.locale,
    () => i18n.locale
  );
}