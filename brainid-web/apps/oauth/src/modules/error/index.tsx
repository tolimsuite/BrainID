import { useLocale } from "../../hooks/use-locale";
import { ErrorCard } from "./components/error-card";

export interface ErrorPageProps {
  code?: string;
  description?: string;
}

export function ErrorPage({ code, description }: Readonly<ErrorPageProps>) {
  useLocale();

  return <ErrorCard code={code} description={description} />;
}