import { DashboardSquare01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@brainid/share-ui";
import { useState } from "react";

import { MgtPage } from "../../../components/mgt-page";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { dingtalkLogo, feishuLogo } from "../../../lib/assets";
import { PlatformLoginOverview } from "./components/platform-login-overview";
import { ProviderConfigPanel } from "./components/platform-integrations";

type PlatformTab = "overview" | "feishu" | "dingtalk";

export function IntegrationPlatformsPage() {
  useLocale();
  const [active, setActive] = useState<PlatformTab>("overview");

  return (
    <MgtPage title={i18n.t("console.thirdParty.pageTitle")}>
      <Tabs value={active} onValueChange={(value) => setActive(value as PlatformTab)}>
        <TabsList aria-label={i18n.t("console.thirdParty.tabs.label")} variant="line">
          <TabsTrigger value="overview">
            <HugeiconsIcon icon={DashboardSquare01Icon} />
            {i18n.t("console.thirdParty.tabs.overview")}
          </TabsTrigger>
          <TabsTrigger value="feishu">
            <img alt="" className="size-4" src={feishuLogo} />
            {i18n.t("console.thirdParty.tabs.feishu")}
          </TabsTrigger>
          <TabsTrigger value="dingtalk">
            <img alt="" className="size-4" src={dingtalkLogo} />
            {i18n.t("console.thirdParty.tabs.dingtalk")}
          </TabsTrigger>
        </TabsList>

        <TabsContent className="mt-4" value="overview">
          <div className="rounded-xl border border-border bg-card text-card-foreground shadow-sm">
            <PlatformLoginOverview />
          </div>
        </TabsContent>
        <TabsContent className="mt-4" value="feishu">
          <ProviderConfigPanel provider="feishu" />
        </TabsContent>
        <TabsContent className="mt-4" value="dingtalk">
          <ProviderConfigPanel provider="dingtalk" />
        </TabsContent>
      </Tabs>
    </MgtPage>
  );
}