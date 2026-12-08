import { useEffect } from "react";

import { i18n } from "../i18n";
import { useLocale } from "./use-locale";

export function useDocumentTitle() {
  const locale = useLocale();

  useEffect(() => {
    document.title = i18n.t("app.title");
  }, [locale]);
}