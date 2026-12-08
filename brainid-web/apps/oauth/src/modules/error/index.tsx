import { useLocale } from "../../hooks/use-locale";
import { i18n } from "../../i18n";
import { ErrorCard } from "./components/error-card";

export interface ErrorPageProps {
  code?: string;
  description?: string;
}

export function ErrorPage({ code, description }: Readonly<ErrorPageProps>) {
  useLocale();

  return <ErrorCard code={code} description={description} />;
}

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