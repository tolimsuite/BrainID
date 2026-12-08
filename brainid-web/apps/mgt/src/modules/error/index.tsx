import { useLocale } from "../../hooks/use-locale";
import { i18n } from "../../i18n";
import { ErrorCard } from "./components/error-card";

export function NotFoundPage() {
  useLocale();

  return (
    <ErrorCard
      description={i18n.t("error.notFoundDescription")}
      title={i18n.t("error.notFoundTitle")}
    />
  );
}

export function GeneralErrorPage() {
  useLocale();

  return (
    <ErrorCard
      description={i18n.t("error.generalDescription")}
      title={i18n.t("error.generalTitle")}
    />
  );
}