import { createFileRoute } from "@tanstack/react-router";

import { OpenAppSettingsPage } from "../../../modules/open-platform/settings";

export const Route = createFileRoute("/(mgt)/oauth2/apps")({
  component: OpenAppSettingsPage
});