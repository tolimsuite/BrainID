import { Download01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { Button } from "@brainid/share-ui";

import { i18n } from "../../../i18n";

export function LogToolbar({
  count,
  exporting,
  onExport
}: Readonly<{
  count: number;
  exporting: boolean;
  onExport: () => void;
}>) {
  return (
    <div className="flex flex-wrap items-center justify-between gap-2">
      <span className="text-sm text-muted-foreground">
        {i18n.t("console.logs.common.count", { count: i18n.formatNumber(count) })}
      </span>
      <Button
        disabled={exporting}
        size="sm"
        type="button"
        variant="secondary"
        onClick={onExport}
      >
        <HugeiconsIcon data-icon="inline-start" icon={Download01Icon} />
        {i18n.t("console.logs.common.export")}
      </Button>
    </div>
  );
}