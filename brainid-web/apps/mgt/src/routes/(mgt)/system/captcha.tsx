import { createFileRoute } from "@tanstack/react-router";

import { SystemCaptchaPage } from "../../../modules/system/captcha";

export const Route = createFileRoute("/(mgt)/system/captcha")({
  component: SystemCaptchaPage
});