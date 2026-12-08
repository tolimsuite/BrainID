import { MgtPage } from "../../../components/mgt-page";
import { PlatformLoginOverview } from "../../../components/platform-login-overview";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";

export function IntegrationPlatformsPage() {
  useLocale();

  return (
    <MgtPage title={i18n.t("console.thirdParty.pageTitle")}>
      <PlatformLoginOverview />
    </MgtPage>
  );
}