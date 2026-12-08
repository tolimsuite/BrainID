import { createFileRoute } from "@tanstack/react-router";

import { OAuthCallbackPage } from "../modules/oauth-callback/oauth-callback-page";

export const Route = createFileRoute("/login_/callback")({
  validateSearch: (search: Record<string, unknown>) => ({
    code: typeof search.code === "string" ? search.code : undefined,
    state: typeof search.state === "string" ? search.state : undefined
  }),
  component: OAuthCallbackRoute
});

function OAuthCallbackRoute() {
  const { code, state } = Route.useSearch();
  return <OAuthCallbackPage code={code} state={state} />;
}