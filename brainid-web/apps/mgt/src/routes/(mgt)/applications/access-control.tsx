import { createFileRoute } from "@tanstack/react-router";

import { AccessControlPage } from "../../../modules/applications/access-control";

export const Route = createFileRoute("/(mgt)/applications/access-control")({
  component: AccessControlPage
});