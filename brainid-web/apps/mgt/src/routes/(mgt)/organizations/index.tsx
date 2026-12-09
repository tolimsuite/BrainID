import { createFileRoute } from "@tanstack/react-router";

import { OrganizationPage } from "../../../modules/organization";

export const Route = createFileRoute("/(mgt)/organizations/")({
  component: OrganizationPage
});