import { createFileRoute } from "@tanstack/react-router";

import { RedisKeysPage } from "../../../modules/monitor/redis-keys";

export const Route = createFileRoute("/(mgt)/monitor/redis-keys")({
  component: RedisKeysPage
});
