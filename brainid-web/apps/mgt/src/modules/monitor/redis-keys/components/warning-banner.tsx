import { AlertCircleIcon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";

import { i18n } from "../../../../i18n";

export function WarningBanner() {
  return (
    <div
      className="flex items-start gap-2 rounded-lg border border-amber-300 bg-amber-50 px-4 py-3 text-sm text-amber-900"
      role="alert"
    >
      <HugeiconsIcon
        className="mt-0.5 shrink-0 text-amber-600"
        icon={AlertCircleIcon}
        size={16}
        strokeWidth={1.8}
      />
      <span>{i18n.t("console.redisKeys.warning")}</span>
    </div>
  );
}