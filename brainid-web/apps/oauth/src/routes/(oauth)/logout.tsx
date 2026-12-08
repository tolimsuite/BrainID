import { createFileRoute } from "@tanstack/react-router";

import { LogoutPage } from "../../modules/logout";

export const Route = createFileRoute("/(oauth)/logout")({
  component: LogoutPage
});