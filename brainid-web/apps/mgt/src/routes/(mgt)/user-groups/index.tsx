import { createFileRoute } from "@tanstack/react-router";

import { UserGroupsPage } from "../../../modules/user-groups";

export const Route = createFileRoute("/(mgt)/user-groups/")({
  component: UserGroupsPage
});