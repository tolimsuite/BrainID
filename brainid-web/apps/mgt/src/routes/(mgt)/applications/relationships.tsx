import { createFileRoute } from "@tanstack/react-router";

import { ApplicationRelationshipsPage } from "../../../modules/applications/relationships";

export const Route = createFileRoute("/(mgt)/applications/relationships")({
  component: ApplicationRelationshipsPage
});