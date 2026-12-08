import { cn, toast } from "@brainid/share-ui";

import { i18n } from "../../../i18n";
import { dingtalkLogo, feishuLogo } from "../../../lib/assets";

export function OtherMethods({ className }: Readonly<{ className?: string }>) {
  function showUnavailable() {
    toast.info(i18n.t("login.methodUnavailable"));
  }

  return (
    <div className={cn("w-full text-center", className)}>
      <p className="text-xs text-muted-foreground">{i18n.t("login.otherMethods")}</p>
      <div className="mt-3 flex items-center justify-center gap-3">
        <button
          aria-label={i18n.t("login.feishu.iconLabel")}
          className="flex size-10 items-center justify-center rounded-full bg-card ring-1 ring-border/60 transition-colors outline-none hover:bg-accent focus-visible:ring-3 focus-visible:ring-ring/50"
          type="button"
          onClick={showUnavailable}
        >
          <img alt="" className="size-6" src={feishuLogo} />
        </button>
        <button
          aria-label={i18n.t("login.dingtalk.iconLabel")}
          className="flex size-10 items-center justify-center rounded-full bg-card ring-1 ring-border/60 transition-colors outline-none hover:bg-accent focus-visible:ring-3 focus-visible:ring-ring/50"
          type="button"
          onClick={showUnavailable}
        >
          <img alt="" className="size-6" src={dingtalkLogo} />
        </button>
      </div>
    </div>
  );
}