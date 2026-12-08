import { createFileRoute } from "@tanstack/react-router";

import { MgtShell } from "../../components/mgt-shell";

export const Route = createFileRoute("/(mgt)")({
  component: MgtShell
});