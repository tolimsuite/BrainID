import { createFileRoute } from "@tanstack/react-router";

import { ForgotPasswordPage } from "../../modules/forgot-password";

export const Route = createFileRoute("/(auth)/forgot-password")({
  component: ForgotPasswordPage
});