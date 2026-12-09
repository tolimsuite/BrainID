import {
  Add01Icon,
  Delete02Icon,
  DeletePutBackIcon,
  Download01Icon,
  RefreshIcon
} from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { Button } from "@brainid/share-ui";

import { i18n } from "../../../i18n";

export function ApplicationToolbar({
  onAdd,
  onBatchDelete,
  onClearCache,
  onExport,
  onReset,
  selectedCount
}: Readonly<{
  onAdd: () => void;
  onBatchDelete: () => void;
  onClearCache: () => void;
  onExport: () => void;
  onReset: () => void;
  selectedCount: number;
}>) {
  return (
    <div className="flex flex-wrap items-center gap-2">
      <Button size="sm" type="button" onClick={onAdd}>
        <HugeiconsIcon data-icon="inline-start" icon={Add01Icon} />
        {i18n.t("console.applications.actions.add")}
      </Button>
      <Button size="sm" type="button" variant="secondary" onClick={onExport}>
        <HugeiconsIcon data-icon="inline-start" icon={Download01Icon} />
        {i18n.t("console.applications.actions.export")}
      </Button>
      <Button
        disabled={selectedCount === 0}
        size="sm"
        type="button"
        variant="destructive"
        onClick={onBatchDelete}
      >
        <HugeiconsIcon data-icon="inline-start" icon={Delete02Icon} />
        {i18n.t("console.applications.actions.batchDelete")}
      </Button>
      <Button size="sm" type="button" variant="outline" onClick={onClearCache}>
        <HugeiconsIcon data-icon="inline-start" icon={DeletePutBackIcon} />
        {i18n.t("console.applications.actions.clearCache")}
      </Button>
      <Button size="sm" type="button" variant="outline" onClick={onReset}>
        <HugeiconsIcon data-icon="inline-start" icon={RefreshIcon} />
        {i18n.t("console.applications.actions.reset")}
      </Button>
    </div>
  );
}