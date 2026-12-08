import { createFileRoute } from "@tanstack/react-router";

import { OverviewPage } from "../../modules/overview";

export const Route = createFileRoute("/(mgt)/")({
  component: OverviewPage
});