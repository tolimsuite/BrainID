import { createFileRoute } from "@tanstack/react-router";

import { IntegrationPlatformsPage } from "../../../modules/integrations/platforms";

export const Route = createFileRoute("/(mgt)/integrations/platforms")({
  component: IntegrationPlatformsPage
});