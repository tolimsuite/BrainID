import { createFileRoute } from "@tanstack/react-router";

import { LogoutPage } from "../modules/logout/logout-page";

export const Route = createFileRoute("/logout")({
  component: LogoutPage
});