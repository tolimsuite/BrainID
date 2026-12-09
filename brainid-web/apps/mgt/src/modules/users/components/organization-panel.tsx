import type { OrganizationNode } from "@brainid/api-client";
import { ArrowDown01Icon, ArrowRight01Icon, Search01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { Button, Input, cn } from "@brainid/share-ui";
import { useState } from "react";

import { i18n } from "../../../i18n";

function filterNodes(nodes: OrganizationNode[], needle: string): OrganizationNode[] {
  if (needle === "") {
    return nodes;
  }
  return nodes.flatMap((node) => {
    const children = filterNodes(node.children, needle);
    const matches = node.name.toLowerCase().includes(needle);
    if (!matches && children.length === 0) {
      return [];
    }
    return [{ ...node, children: matches ? node.children : children }];
  });
}

export function OrganizationPanel({
  onSelect,
  organizations,
  selected
}: Readonly<{
  onSelect: (organizationId: string | null) => void;
  organizations: OrganizationNode[];
  selected: string | null;
}>) {
  const [needle, setNeedle] = useState("");
  const [collapsed, setCollapsed] = useState<Set<string>>(new Set());
  const visible = filterNodes(organizations, needle.trim().toLowerCase());

  function toggleCollapse(id: string) {
    setCollapsed((previous) => {
      const next = new Set(previous);
      if (next.has(id)) {
        next.delete(id);
      } else {
        next.add(id);
      }
      return next;
    });
  }

  function renderNodes(nodes: OrganizationNode[], depth: number) {
    return nodes.map((node) => {
      const disabled = node.effectiveStatus === "disabled";
      const isCollapsed = collapsed.has(node.id);
      return (
        <div key={node.id}>
          <div className="flex items-center gap-1" style={{ paddingLeft: depth * 16 + 4 }}>
            {node.children.length > 0 ? (
              <Button
                aria-label={i18n.t(isCollapsed
                  ? "console.organization.table.expandNode"
                  : "console.organization.table.collapseNode")}
                size="icon-xs"
                variant="ghost"
                onClick={() => toggleCollapse(node.id)}
              >
                <HugeiconsIcon
                  icon={isCollapsed ? ArrowRight01Icon : ArrowDown01Icon}
                  size={14}
                  strokeWidth={1.8}
                />
              </Button>
            ) : (
              <span className="inline-block size-6" />
            )}
            <Button
              className={cn("min-w-0 flex-1 justify-start px-2", selected === node.id && "font-medium")}
              size="sm"
              title={node.name}
              variant={selected === node.id ? "secondary" : "ghost"}
              onClick={() => onSelect(node.id)}
            >
              <span className={cn("truncate", disabled && "text-destructive")}>{node.name}</span>
            </Button>
          </div>
          {!isCollapsed && node.children.length > 0
            ? renderNodes(node.children, depth + 1)
            : null}
        </div>
      );
    });
  }

  return (
    <aside className="flex w-full flex-col gap-3 rounded-xl border border-border bg-card p-3 lg:w-64">
      <div className="relative">
        <Input
          className="h-9 pr-8"
          placeholder={i18n.t("console.users.organizations.searchPlaceholder")}
          value={needle}
          onChange={(event) => setNeedle(event.target.value)}
        />
        <HugeiconsIcon
          className="pointer-events-none absolute top-1/2 right-2.5 -translate-y-1/2 text-muted-foreground"
          icon={Search01Icon}
          size={15}
        />
      </div>
      <div className="flex flex-col gap-0.5">
        <Button
          className={cn("w-full justify-start", selected === null && "font-medium")}
          size="sm"
          variant={selected === null ? "secondary" : "ghost"}
          onClick={() => onSelect(null)}
        >
          {i18n.t("console.users.organizations.all")}
        </Button>
        <Button
          className={cn("w-full justify-start", selected === "none" && "font-medium")}
          size="sm"
          variant={selected === "none" ? "secondary" : "ghost"}
          onClick={() => onSelect("none")}
        >
          {i18n.t("console.users.organizations.none")}
        </Button>
        {visible.length === 0 ? (
          <p className="px-2 py-3 text-xs text-muted-foreground">
            {i18n.t("console.users.organizations.empty")}
          </p>
        ) : (
          renderNodes(visible, 0)
        )}
      </div>
    </aside>
  );
}