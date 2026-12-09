import type { ApplicationNode } from "@brainid/api-client";
import {
  Badge,
  Checkbox,
  Switch,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
  cn
} from "@brainid/share-ui";

import { RowAction } from "../../../components/row-action";
import { i18n } from "../../../i18n";

export function ApplicationTable({
  allSelected,
  bare = false,
  items,
  loading,
  onDelete,
  onDetail,
  onEdit,
  onToggleSelect,
  onToggleSelectAll,
  onToggleStatus,
  selected,
  someSelected,
  togglingId
}: Readonly<{
  allSelected: boolean;
  bare?: boolean;
  items: ApplicationNode[];
  loading: boolean;
  onDelete: (application: ApplicationNode) => void;
  onDetail: (application: ApplicationNode) => void;
  onEdit: (application: ApplicationNode) => void;
  onToggleSelect: (id: string, selected: boolean) => void;
  onToggleSelectAll: (selected: boolean) => void;
  onToggleStatus: (application: ApplicationNode, active: boolean) => void;
  selected: Set<string>;
  someSelected: boolean;
  togglingId: string | null;
}>) {
  return (
    <div
      className={cn(
        !bare && "overflow-hidden rounded-xl border border-border bg-card",
        loading ? "opacity-60 transition-opacity" : "transition-opacity"
      )}
    >
      <Table>
        <TableHeader>
          <TableRow className="bg-muted/40 hover:bg-muted/40">
            <TableHead className="w-12">
              <Checkbox
                aria-label={i18n.t("console.applications.table.selectAll")}
                checked={someSelected ? "indeterminate" : allSelected}
                onCheckedChange={(checked) => onToggleSelectAll(checked === true)}
              />
            </TableHead>
            <TableHead className="w-24">{i18n.t("console.applications.table.id")}</TableHead>
            <TableHead className="w-40">{i18n.t("console.applications.table.clientId")}</TableHead>
            <TableHead className="w-56">{i18n.t("console.applications.table.name")}</TableHead>
            <TableHead className="w-56">{i18n.t("console.applications.table.intro")}</TableHead>
            <TableHead>{i18n.t("console.applications.table.redirects")}</TableHead>
            <TableHead className="w-32">{i18n.t("console.applications.table.status")}</TableHead>
            <TableHead className="w-56">{i18n.t("console.applications.table.actions")}</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {items.length === 0 ? (
            <TableRow>
              <TableCell className="py-12 text-center text-muted-foreground" colSpan={8}>
                {loading
                  ? i18n.t("console.applications.table.loading")
                  : i18n.t("console.applications.table.empty")}
              </TableCell>
            </TableRow>
          ) : (
            items.map((application) => {
              const active = application.status === "active";
              const initial = application.name.trim().charAt(0).toUpperCase();
              return (
                <TableRow
                  data-state={selected.has(application.id) ? "selected" : undefined}
                  key={application.id}
                >
                  <TableCell>
                    <Checkbox
                      aria-label={application.name}
                      checked={selected.has(application.id)}
                      onCheckedChange={(checked) =>
                        onToggleSelect(application.id, checked === true)}
                    />
                  </TableCell>
                  <TableCell className="font-mono text-xs">{application.id}</TableCell>
                  <TableCell className="text-muted-foreground">{application.clientId}</TableCell>
                  <TableCell>
                    <div className="flex items-center gap-2">
                      {application.logo === null || application.logo === undefined ? (
                        <span className="flex size-10 shrink-0 items-center justify-center rounded-lg bg-muted text-sm font-semibold text-muted-foreground">
                          {initial}
                        </span>
                      ) : (
                        <img
                          alt=""
                          className="size-10 shrink-0 rounded-lg object-cover"
                          src={application.logo}
                        />
                      )}
                      <span className="truncate font-medium">{application.name}</span>
                    </div>
                  </TableCell>
                  <TableCell>
                    <span className="line-clamp-2 text-muted-foreground">
                      {application.intro ?? "—"}
                    </span>
                  </TableCell>
                  <TableCell>
                    <div className="flex flex-col gap-0.5">
                      {application.redirectUris.length === 0 ? (
                        <span className="text-muted-foreground">—</span>
                      ) : (
                        application.redirectUris.map((uri) => (
                          <span className="truncate text-success" key={uri} title={uri}>
                            {uri}
                          </span>
                        ))
                      )}
                    </div>
                  </TableCell>
                  <TableCell>
                    <div className="flex items-center gap-2">
                      <Switch
                        aria-label={application.name}
                        checked={active}
                        disabled={togglingId === application.id}
                        onCheckedChange={(checked) => onToggleStatus(application, checked)}
                      />
                      <span className="text-sm text-muted-foreground">
                        {i18n.t(active
                          ? "console.applications.table.enabled"
                          : "console.applications.table.disabled")}
                      </span>
                    </div>
                  </TableCell>
                  <TableCell>
                    <div className="flex items-center gap-2 whitespace-nowrap">
                      <RowAction variant="link-success" onClick={() => onDetail(application)}>
                        {i18n.t("console.applications.table.view")}
                      </RowAction>
                      <RowAction onClick={() => onEdit(application)}>
                        {i18n.t("console.applications.table.edit")}
                      </RowAction>
                      <RowAction variant="link-destructive" onClick={() => onDelete(application)}>
                        {i18n.t("console.applications.table.delete")}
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