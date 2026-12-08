import { createFileRoute } from "@tanstack/react-router";

import { RedisBoardPage } from "../../../modules/monitor/redis";

export const Route = createFileRoute("/(mgt)/monitor/redis")({
  component: RedisBoardPage
});
