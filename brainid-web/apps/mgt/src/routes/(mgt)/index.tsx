import { createFileRoute } from "@tanstack/react-router";

import { OverviewPage } from "../../modules/databoard/overview";

export const Route = createFileRoute("/(mgt)/")({
  component: OverviewPage
});