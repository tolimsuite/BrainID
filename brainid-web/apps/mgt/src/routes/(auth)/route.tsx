import { Outlet, createFileRoute } from "@tanstack/react-router";
import { SiteLogo } from "@brainid/share-ui";

import { useLocale } from "../../hooks/use-locale";
import { i18n } from "../../i18n";
import { brainIdLogo } from "../../lib/assets";

export const Route = createFileRoute("/(auth)")({
  component: AuthLayout
});

function AuthLayout() {
  useLocale();

  return (
    <>
      <div className="fixed top-5 left-5 z-10">
        <SiteLogo
          alt={i18n.t("app.title")}
          label={i18n.t("app.title")}
          labelClassName="text-xl"
          src={brainIdLogo}
        />
      </div>
      <Outlet />
    </>
  );
}