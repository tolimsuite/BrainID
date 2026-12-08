import { createFileRoute } from "@tanstack/react-router";

import { DevicePage } from "../modules/device/device-page";

export const Route = createFileRoute("/device")({
  component: DevicePage
});