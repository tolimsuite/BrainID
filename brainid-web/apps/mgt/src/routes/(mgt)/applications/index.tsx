import { createFileRoute } from "@tanstack/react-router";

import { ApplicationsPage } from "../../../modules/applications";

export const Route = createFileRoute("/(mgt)/applications/")({
  component: ApplicationsPage
});