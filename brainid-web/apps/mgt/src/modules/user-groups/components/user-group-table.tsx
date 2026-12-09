import type { UserGroupNode } from "@brainid/api-client";
import { DragDropVerticalIcon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import {
  Badge,
  Checkbox,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
  cn
} from "@brainid/share-ui";
import { useState } from "react";

import { RowAction } from "../../../components/row-action";
import { i18n } from "../../../i18n";

export function UserGroupTable({
  allSelected,
  items,
  loading,
  onDelete,
  onDetail,
  onEdit,
  onReorder,
  onToggleSelect,
  onToggleSelectAll,
  selected,
  someSelected
}: Readonly<{
  allSelected: boolean;
  items: UserGroupNode[];
  loading: boolean;
  onDelete: (group: UserGroupNode) => void;
  onDetail: (group: UserGroupNode) => void;
  onEdit: (group: UserGroupNode) => void;
  onReorder: (orderedIds: string[]) => void;
  onToggleSelect: (id: string, selected: boolean) => void;
  onToggleSelectAll: (selected: boolean) => void;
  selected: Set<string>;
  someSelected: boolean;
}>) {
  const [draggingId, setDraggingId] = useState<string | null>(null);

  function dropOn(target: UserGroupNode) {
    const sourceId = draggingId;
    setDraggingId(null);
    if (sourceId === null || sourceId === target.id) {
      return;
    }
    const orderedIds = items.map((group) => group.id).filter((id) => id !== sourceId);
    const targetIndex = orderedIds.indexOf(target.id);
    if (targetIndex < 0) {
      return;
    }
    orderedIds.splice(targetIndex, 0, sourceId);
    const unchanged =
      orderedIds.length === items.length &&
      orderedIds.every((id, index) => id === items[index].id);
    if (!unchanged) {
      onReorder(orderedIds);
    }
  }

  return (
    <div
      className={cn(
        "overflow-hidden rounded-xl border border-border bg-card",
        loading ? "opacity-60 transition-opacity" : "transition-opacity"
      )}
    >
      <Table>
        <TableHeader>
          <TableRow className="bg-muted/40 hover:bg-muted/40">
            <TableHead className="w-12">
              <Checkbox
                aria-label={i18n.t("console.userGroups.table.selectAll")}
                checked={someSelected ? "indeterminate" : allSelected}
                onCheckedChange={(checked) => onToggleSelectAll(checked === true)}
              />
            </TableHead>
            <TableHead className="w-16">{i18n.t("console.userGroups.table.drag")}</TableHead>
            <TableHead>{i18n.t("console.userGroups.table.name")}</TableHead>
            <TableHead>{i18n.t("console.userGroups.table.code")}</TableHead>
            <TableHead className="w-28">{i18n.t("console.userGroups.table.status")}</TableHead>
            <TableHead className="w-24">{i18n.t("console.userGroups.table.memberCount")}</TableHead>
            <TableHead className="w-64">{i18n.t("console.userGroups.table.actions")}</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {items.length === 0 ? (
            <TableRow>
              <TableCell className="py-12 text-center text-muted-foreground" colSpan={7}>
                {loading
                  ? i18n.t("console.userGroups.table.loading")
                  : i18n.t("console.userGroups.table.empty")}
              </TableCell>
            </TableRow>
          ) : (
            items.map((group) => {
              const disabled = group.status === "disabled";
              return (
                <TableRow
                  data-state={selected.has(group.id) ? "selected" : undefined}
                  key={group.id}
                  onDragOver={(event) => {
                    if (draggingId !== null) {
                      event.preventDefault();
                    }
                  }}
                  onDrop={() => dropOn(group)}
                >
                  <TableCell>
                    <Checkbox
                      aria-label={group.name}
                      checked={selected.has(group.id)}
                      onCheckedChange={(checked) => onToggleSelect(group.id, checked === true)}
                    />
                  </TableCell>
                  <TableCell>
                    <span
                      aria-hidden
                      className="inline-flex cursor-grab text-muted-foreground active:cursor-grabbing"
                      draggable
                      onDragEnd={() => setDraggingId(null)}
                      onDragStart={() => setDraggingId(group.id)}
                    >
                      <HugeiconsIcon icon={DragDropVerticalIcon} size={16} strokeWidth={1.8} />
                    </span>
                  </TableCell>
                  <TableCell className={cn("font-medium", disabled && "text-destructive")}>
                    {group.name}
                  </TableCell>
                  <TableCell className={cn(disabled && "text-destructive")}>{group.code}</TableCell>
                  <TableCell>
                    <Badge variant={disabled ? "destructive" : "success"}>
                      {i18n.t(disabled
                        ? "console.userGroups.filters.statusDisabled"
                        : "console.userGroups.filters.statusNormal")}
                    </Badge>
                  </TableCell>
                  <TableCell>
                    {i18n.t("console.userGroups.table.people", {
                      count: i18n.formatNumber(Number(group.memberCount))
                    })}
                  </TableCell>
                  <TableCell>
                    <div className="flex items-center gap-2 whitespace-nowrap">
                      <RowAction variant="link-success" onClick={() => onDetail(group)}>
                        {i18n.t("console.userGroups.table.detail")}
                      </RowAction>
                      <RowAction onClick={() => onEdit(group)}>
                        {i18n.t("console.userGroups.table.edit")}
                      </RowAction>
                      <RowAction variant="link-destructive" onClick={() => onDelete(group)}>
                        {i18n.t("console.userGroups.table.delete")}
                      </RowAction>
                    </div>
                  </TableCell>
                </TableRow>
              );
            })
          )}
        </TableBody>
      </Table>
    </div>
  );
}