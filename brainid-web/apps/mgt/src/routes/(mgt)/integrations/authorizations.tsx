import { createFileRoute } from "@tanstack/react-router";

import { IntegrationAuthorizationsPage } from "../../../modules/integrations/authorizations";

export const Route = createFileRoute("/(mgt)/integrations/authorizations")({
  component: IntegrationAuthorizationsPage
});