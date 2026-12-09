import type { OrganizationNode } from "@brainid/api-client";
import {
  ArrowDown01Icon,
  ArrowRight01Icon,
  DragDropVerticalIcon
} from "@hugeicons/core-free-icons";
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
import type { ReactNode } from "react";

import { i18n } from "../../../i18n";
import { findOrganization, siblingsOf } from "../model";

interface OrganizationTableProps {
  allSelected: boolean;
  collapsed: Set<string>;
  loading: boolean;
  onAddChild: (node: OrganizationNode) => void;
  onDelete: (node: OrganizationNode) => void;
  onDetail: (node: OrganizationNode) => void;
  onEdit: (node: OrganizationNode) => void;
  onReorder: (parentId: string | null, orderedIds: string[]) => void;
  onToggleCollapse: (id: string) => void;
  onToggleSelect: (id: string, selected: boolean) => void;
  onToggleSelectAll: (selected: boolean) => void;
  selected: Set<string>;
  someSelected: boolean;
  tree: OrganizationNode[];
}

export function OrganizationTable({
  allSelected,
  collapsed,
  loading,
  onAddChild,
  onDelete,
  onDetail,
  onEdit,
  onReorder,
  onToggleCollapse,
  onToggleSelect,
  onToggleSelectAll,
  selected,
  someSelected,
  tree
}: Readonly<OrganizationTableProps>) {
  const [draggingId, setDraggingId] = useState<string | null>(null);

  function dropOn(target: OrganizationNode) {
    const sourceId = draggingId;
    setDraggingId(null);
    if (sourceId === null || sourceId === target.id) {
      return;
    }
    const source = findOrganization(tree, sourceId);
    if (!source || source.parentId !== target.parentId) {
      return;
    }
    const siblings = siblingsOf(tree, target.parentId ?? null);
    const orderedIds = siblings.map((node) => node.id).filter((id) => id !== source.id);
    const targetIndex = orderedIds.indexOf(target.id);
    if (targetIndex < 0) {
      return;
    }
    orderedIds.splice(targetIndex, 0, source.id);
    const unchanged =
      orderedIds.length === siblings.length &&
      orderedIds.every((id, index) => id === siblings[index].id);
    if (!unchanged) {
      onReorder(target.parentId ?? null, orderedIds);
    }
  }

  function renderRows(nodes: OrganizationNode[], depth: number): ReactNode[] {
    return nodes.flatMap((node) => {
      const disabled = node.effectiveStatus === "disabled";
      const isCollapsed = collapsed.has(node.id);
      const rows: ReactNode[] = [
        <TableRow
          data-state={selected.has(node.id) ? "selected" : undefined}
          key={node.id}
          onDragOver={(event) => {
            if (draggingId !== null) {
              event.preventDefault();
            }
          }}
          onDrop={() => dropOn(node)}
        >
          <TableCell>
            <Checkbox
              aria-label={node.name}
              checked={selected.has(node.id)}
              onCheckedChange={(checked) => onToggleSelect(node.id, checked === true)}
            />
          </TableCell>
          <TableCell>
            <span
              aria-hidden
              className="inline-flex cursor-grab text-muted-foreground active:cursor-grabbing"
              draggable
              onDragEnd={() => setDraggingId(null)}
              onDragStart={() => setDraggingId(node.id)}
            >
              <HugeiconsIcon icon={DragDropVerticalIcon} size={16} strokeWidth={1.8} />
            </span>
          </TableCell>
          <TableCell>
            <div className="flex items-center gap-1" style={{ paddingLeft: depth * 20 }}>
              {node.children.length > 0 ? (
                <button
                  aria-label={i18n.t(isCollapsed
                    ? "console.organization.table.expandNode"
                    : "console.organization.table.collapseNode")}
                  className="rounded p-0.5 text-muted-foreground outline-none hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50"
                  type="button"
                  onClick={() => onToggleCollapse(node.id)}
                >
                  <HugeiconsIcon
                    icon={isCollapsed ? ArrowRight01Icon : ArrowDown01Icon}
                    size={14}
                    strokeWidth={1.8}
                  />
                </button>
              ) : (
                <span className="inline-block size-4" />
              )}
              <span className={cn("font-medium", disabled && "text-destructive")}>
                {node.name}
              </span>
            </div>
          </TableCell>
          <TableCell className={cn(disabled && "text-destructive")}>{node.code}</TableCell>
          <TableCell>
            <div className="flex flex-wrap items-center gap-2">
              <Badge variant={disabled ? "destructive" : "success"}>
                {i18n.t(disabled
                  ? "console.organization.filters.statusDisabled"
                  : "console.organization.filters.statusNormal")}
              </Badge>
              {node.status === "inherit" ? (
                <span className="text-xs text-muted-foreground">
                  {i18n.t("console.organization.table.inheritSuffix")}
                </span>
              ) : null}
            </div>
          </TableCell>
          <TableCell>
            {i18n.t("console.organization.table.people", {
              count: i18n.formatNumber(Number(node.memberCount))
            })}
          </TableCell>
          <TableCell>
            <div className="flex items-center gap-3 text-sm">
              <button
                className="text-primary hover:underline"
                type="button"
                onClick={() => onDetail(node)}
              >
                {i18n.t("console.organization.table.detail")}
              </button>
              <button
                className="text-primary hover:underline"
                type="button"
                onClick={() => onEdit(node)}
              >
                {i18n.t("console.organization.table.edit")}
              </button>
              <button
                className="text-primary hover:underline"
                type="button"
                onClick={() => onAddChild(node)}
              >
                {i18n.t("console.organization.table.addChild")}
              </button>
              <button
                className="text-destructive hover:underline"
                type="button"
                onClick={() => onDelete(node)}
              >
                {i18n.t("console.organization.table.delete")}
              </button>
            </div>
          </TableCell>
        </TableRow>
      ];
      if (!isCollapsed) {
        rows.push(...renderRows(node.children, depth + 1));
      }
      return rows;
    });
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
                aria-label={i18n.t("console.organization.table.selectAll")}
                checked={someSelected ? "indeterminate" : allSelected}
                onCheckedChange={(checked) => onToggleSelectAll(checked === true)}
              />
            </TableHead>
            <TableHead className="w-16">
              {i18n.t("console.organization.table.drag")}
            </TableHead>
            <TableHead>{i18n.t("console.organization.table.name")}</TableHead>
            <TableHead>{i18n.t("console.organization.table.code")}</TableHead>
            <TableHead className="w-36">{i18n.t("console.organization.table.status")}</TableHead>
            <TableHead className="w-36">
              {i18n.t("console.organization.table.memberCount")}
            </TableHead>
            <TableHead className="w-72">{i18n.t("console.organization.table.actions")}</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {tree.length === 0 ? (
            <TableRow>
              <TableCell className="py-12 text-center text-muted-foreground" colSpan={7}>
                {loading
                  ? i18n.t("console.organization.table.loading")
                  : i18n.t("console.organization.table.empty")}
              </TableCell>
            </TableRow>
          ) : (
            renderRows(tree, 0)
          )}
        </TableBody>
      </Table>
    </div>
  );
}