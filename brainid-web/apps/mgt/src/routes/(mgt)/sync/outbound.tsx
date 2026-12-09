import { createFileRoute } from "@tanstack/react-router";

import { SyncOutboundPage } from "../../../modules/sync/outbound";

export const Route = createFileRoute("/(mgt)/sync/outbound")({
  component: SyncOutboundPage
});