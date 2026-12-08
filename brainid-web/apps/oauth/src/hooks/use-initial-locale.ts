import { applyDocumentLang, resolveInitialLocale } from "@brainid/share-i18n";
import { useEffect, useState } from "react";

import { i18n } from "../i18n";

export function useInitialLocale(): boolean {
  const [ready, setReady] = useState(false);

  useEffect(() => {
    const target = resolveInitialLocale(i18n.availableLocales, i18n.locale);
    if (target === i18n.locale) {
      setReady(true);
      return;
    }
    applyDocumentLang(target);
    let active = true;
    void i18n.setLocale(target).finally(() => {
      if (active) {
        setReady(true);
      }
    });
    return () => {
      active = false;
    };
  }, []);

  return ready;
}