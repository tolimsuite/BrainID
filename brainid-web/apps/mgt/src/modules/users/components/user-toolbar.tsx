import {
  Add01Icon,
  Delete02Icon,
  Download01Icon,
  Logout01Icon,
  RefreshIcon,
  UserBlock01Icon
} from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { Button } from "@brainid/share-ui";

import { i18n } from "../../../i18n";

export function UserToolbar({
  onAdd,
  onBatchDelete,
  onBatchLogout,
  onExport,
  onLogoutAll,
  onReset,
  selectedCount
}: Readonly<{
  onAdd: () => void;
  onBatchDelete: () => void;
  onBatchLogout: () => void;
  onExport: () => void;
  onLogoutAll: () => void;
  onReset: () => void;
  selectedCount: number;
}>) {
  const noneSelected = selectedCount === 0;

  return (
    <div className="flex flex-wrap items-center gap-2">
      <Button size="sm" type="button" onClick={onAdd}>
        <HugeiconsIcon data-icon="inline-start" icon={Add01Icon} />
        {i18n.t("console.users.actions.add")}
      </Button>
      <Button size="sm" type="button" variant="secondary" onClick={onExport}>
        <HugeiconsIcon data-icon="inline-start" icon={Download01Icon} />
        {i18n.t("console.users.actions.export")}
      </Button>
      <Button
        disabled={noneSelected}
        size="sm"
        type="button"
        variant="destructive"
        onClick={onBatchDelete}
      >
        <HugeiconsIcon data-icon="inline-start" icon={Delete02Icon} />
        {i18n.t("console.users.actions.batchDelete")}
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