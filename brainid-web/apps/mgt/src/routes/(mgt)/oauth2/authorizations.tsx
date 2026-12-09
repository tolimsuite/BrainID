import { createFileRoute } from "@tanstack/react-router";

import { AuthorizationsPage } from "../../../modules/open-platform/authorizations";

export const Route = createFileRoute("/(mgt)/oauth2/authorizations")({
  component: AuthorizationsPage
});