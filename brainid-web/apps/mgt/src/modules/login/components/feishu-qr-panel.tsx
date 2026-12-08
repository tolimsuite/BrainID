import { cn } from "@brainid/share-ui";

import { i18n } from "../../../i18n";
import { OtherMethods } from "./other-methods";
import { QrPlaceholder } from "./qr-placeholder";

export function FeishuQrPanel({ className }: Readonly<{ className?: string }>) {
  return (
    <section className={cn("flex-col items-center gap-8", className)}>
      <h2 className="text-lg font-medium">
        <a
          className="text-primary hover:underline"
          href="https://www.feishu.cn/download"
          rel="noopener noreferrer"
          target="_blank"
        >
          {i18n.t("login.feishu.app")}
        </a>
        {i18n.t("login.feishu.scanSuffix")}
      </h2>
      <div className="mx-auto w-full max-w-44 rounded-xl bg-card p-2.5 shadow-md ring-1 ring-border/60">
        <QrPlaceholder className="w-full" />
      </div>
      <OtherMethods />
    </section>
  );
}
