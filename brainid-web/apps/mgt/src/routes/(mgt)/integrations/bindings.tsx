import { createFileRoute } from "@tanstack/react-router";

import { IntegrationBindingsPage } from "../../../modules/integrations/bindings";

export const Route = createFileRoute("/(mgt)/integrations/bindings")({
  component: IntegrationBindingsPage
});