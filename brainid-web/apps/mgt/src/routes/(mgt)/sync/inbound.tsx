import { createFileRoute } from "@tanstack/react-router";

import { SyncInboundPage } from "../../../modules/sync/inbound";

export const Route = createFileRoute("/(mgt)/sync/inbound")({
  component: SyncInboundPage
});