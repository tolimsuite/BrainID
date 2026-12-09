import { createFileRoute } from "@tanstack/react-router";

import { UserRecycleBinPage } from "../../../modules/users/recycle-bin";

export const Route = createFileRoute("/(mgt)/users/recycle-bin")({
  component: UserRecycleBinPage
});