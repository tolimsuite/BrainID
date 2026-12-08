import { createFileRoute } from "@tanstack/react-router";

import { LoginPage } from "../modules/login/login-page";

export const Route = createFileRoute("/login")({
  validateSearch: (search: Record<string, unknown>): { redirect?: string } =>
    typeof search.redirect === "string" ? { redirect: search.redirect } : {},
  component: LoginRoute
});

function LoginRoute() {
  const search = Route.useSearch();
  return <LoginPage redirect={search.redirect} />;
}