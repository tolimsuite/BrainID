import { createFileRoute } from "@tanstack/react-router";

import { CallbackPage } from "../../modules/callback";

export const Route = createFileRoute("/(oauth)/callback")({
  validateSearch: (search: Record<string, unknown>) => ({
    code: typeof search.code === "string" ? search.code : undefined,
    state: typeof search.state === "string" ? search.state : undefined
  }),
  component: CallbackRoute
});

function CallbackRoute() {
  const { code, state } = Route.useSearch();
  return <CallbackPage code={code} state={state} />;
}