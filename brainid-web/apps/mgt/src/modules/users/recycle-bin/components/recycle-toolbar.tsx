import {
  ArrowReloadHorizontalIcon,
  Delete02Icon,
  Download01Icon,
  Logout01Icon,
  RefreshIcon,
  UserBlock01Icon
} from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { Button } from "@brainid/share-ui";

import { i18n } from "../../../../i18n";

export function RecycleToolbar({
  onBatchLogout,
  onBatchPurge,
  onBatchRestore,
  onExport,
  onLogoutAll,
  onReset,
  selectedCount
}: Readonly<{
  onBatchLogout: () => void;
  onBatchPurge: () => void;
  onBatchRestore: () => void;
  onExport: () => void;
  onLogoutAll: () => void;
  onReset: () => void;
  selectedCount: number;
}>) {
  const noneSelected = selectedCount === 0;

  return (
    <div className="flex flex-wrap items-center gap-2">
      <Button size="sm" type="button" variant="secondary" onClick={onExport}>
        <HugeiconsIcon data-icon="inline-start" icon={Download01Icon} />
        {i18n.t("console.users.actions.export")}
      </Button>
      <Button
        disabled={noneSelected}
        size="sm"
        type="button"
        variant="outline"
        onClick={onBatchRestore}
      >
        <HugeiconsIcon data-icon="inline-start" icon={ArrowReloadHorizontalIcon} />
        {i18n.t("console.users.recycle.actions.batchRestore")}
      </Button>
      <Button
        disabled={noneSelected}
        size="sm"
        type="button"
        variant="destructive"
        onClick={onBatchPurge}
      >
        <HugeiconsIcon data-icon="inline-start" icon={Delete02Icon} />
        {i18n.t("console.users.recycle.actions.batchPurge")}
      </Button>
      <Button
        disabled={noneSelected}
        size="sm"
        type="button"
        variant="destructive"
        onClick={onBatchLogout}
      >
        <HugeiconsIcon data-icon="inline-start" icon={Logout01Icon} />
        {i18n.t("console.users.actions.batchLogout")}
      </Button>
      <Button size="sm" type="button" variant="destructive" onClick={onLogoutAll}>
        <HugeiconsIcon data-icon="inline-start" icon={UserBlock01Icon} />
        {i18n.t("console.users.actions.logoutAll")}
      </Button>
      <Button size="sm" type="button" variant="outline" onClick={onReset}>
        <HugeiconsIcon data-icon="inline-start" icon={RefreshIcon} />
        {i18n.t("console.users.actions.reset")}
      </Button>
    </div>
  );
}