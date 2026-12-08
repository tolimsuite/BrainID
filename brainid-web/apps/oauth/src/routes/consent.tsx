import { createFileRoute } from "@tanstack/react-router";

import { ConsentPage } from "../modules/consent/consent-page";

export const Route = createFileRoute("/consent")({
  validateSearch: (search: Record<string, unknown>) => ({
    client_id: typeof search.client_id === "string" ? search.client_id : undefined,
    scope: typeof search.scope === "string" ? search.scope : undefined,
    state: typeof search.state === "string" ? search.state : undefined,
    user_code: typeof search.user_code === "string" ? search.user_code : undefined
  }),
  component: ConsentRoute
});

function ConsentRoute() {
  const search = Route.useSearch();
  return (
    <ConsentPage
      clientId={search.client_id}
      scope={search.scope}
      state={search.state}
      userCode={search.user_code}
    />
  );
}