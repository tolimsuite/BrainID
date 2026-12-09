import { createFileRoute } from "@tanstack/react-router";

import { SmsVerificationPage } from "../../../modules/verification/sms";

export const Route = createFileRoute("/(mgt)/verification/sms")({
  component: SmsVerificationPage
});