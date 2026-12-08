import { createFileRoute, useLocation } from "@tanstack/react-router";

import { ComingSoonPanel } from "../../components/coming-soon-panel";
import { MgtPage } from "../../components/mgt-page";
import { useLocale } from "../../hooks/use-locale";
import { i18n } from "../../i18n";
import { findMgtNavItem } from "../../lib/mgt-nav";

export const Route = createFileRoute("/(mgt)/$")({
  component: MgtPlaceholderPage
});

function MgtPlaceholderPage() {
  useLocale();
  const location = useLocation();
  const current = findMgtNavItem(location.pathname);

  return (
    <MgtPage
      title={current ? i18n.t(current.labelKey) : i18n.t("console.placeholder.title")}
    >
      <ComingSoonPanel />
    </MgtPage>
  );
}