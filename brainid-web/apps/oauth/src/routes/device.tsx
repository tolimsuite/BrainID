import { createFileRoute } from "@tanstack/react-router";

import { DevicePage } from "../modules/device";

export const Route = createFileRoute("/device")({
  component: DevicePage
});