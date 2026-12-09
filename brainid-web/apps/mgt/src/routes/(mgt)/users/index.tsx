import { createFileRoute } from "@tanstack/react-router";

import { UsersPage } from "../../../modules/users";

export const Route = createFileRoute("/(mgt)/users/")({
  component: UsersPage
});