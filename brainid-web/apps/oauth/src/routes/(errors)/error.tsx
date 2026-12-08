import { createFileRoute } from "@tanstack/react-router";

import { ErrorPage } from "../../modules/error";

export const Route = createFileRoute("/(errors)/error")({
  validateSearch: (search: Record<string, unknown>) => ({
    error: typeof search.error === "string" ? search.error : undefined,
    error_description:
      typeof search.error_description === "string" ? search.error_description : undefined
  }),
  component: ErrorRoute
});

function ErrorRoute() {
  const search = Route.useSearch();
  return <ErrorPage code={search.error} description={search.error_description} />;
}