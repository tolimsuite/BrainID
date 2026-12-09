import type { UserSummary } from "@brainid/api-client";
import { ArrowDown01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import {
  Avatar,
  AvatarFallback,
  Badge,
  Checkbox,
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
  cn
} from "@brainid/share-ui";

import { i18n } from "../../../i18n";

export function UserTable({
  allSelected,
  items,
  loading,
  onBindings,
  onDelete,
  onDetail,
  onEdit,
  onLoginRecords,
  onPassword,
  onToggleSelect,
  onToggleSelectAll,
  selected,
  someSelected
}: Readonly<{
  allSelected: boolean;
  items: UserSummary[];
  loading: boolean;
  onBindings: (user: UserSummary) => void;
  onDelete: (user: UserSummary) => void;
  onDetail: (user: UserSummary) => void;
  onEdit: (user: UserSummary) => void;
  onLoginRecords: (user: UserSummary) => void;
  onPassword: (user: UserSummary) => void;
  onToggleSelect: (id: string, selected: boolean) => void;
  onToggleSelectAll: (selected: boolean) => void;
  selected: Set<string>;
  someSelected: boolean;
}>) {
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
                aria-label={i18n.t("console.users.table.selectAll")}
                checked={someSelected ? "indeterminate" : allSelected}
                onCheckedChange={(checked) => onToggleSelectAll(checked === true)}
              />
            </TableHead>
            <TableHead className="w-32">{i18n.t("console.users.table.id")}</TableHead>
            <TableHead className="w-32">{i18n.t("console.users.table.source")}</TableHead>
            <TableHead className="w-56">{i18n.t("console.users.table.name")}</TableHead>
            <TableHead className="w-56">{i18n.t("console.users.table.bindings")}</TableHead>
            <TableHead>{i18n.t("console.users.table.organizations")}</TableHead>
            <TableHead className="w-64">{i18n.t("console.users.table.actions")}</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {items.length === 0 ? (
            <TableRow>
              <TableCell className="py-12 text-center text-muted-foreground" colSpan={7}>
                {loading
                  ? i18n.t("console.users.table.loading")
                  : i18n.t("console.users.table.empty")}
              </TableCell>
            </TableRow>
          ) : (
            items.map((user) => {
              const initial = (user.displayName ?? user.loginName ?? "?")
                .trim()
                .charAt(0)
                .toUpperCase();
              return (
                <TableRow
                  data-state={selected.has(user.id) ? "selected" : undefined}
                  key={user.id}
                >
                  <TableCell>
                    <Checkbox
                      aria-label={user.loginName}
                      checked={selected.has(user.id)}
                      onCheckedChange={(checked) => onToggleSelect(user.id, checked === true)}
                    />
                  </TableCell>
                  <TableCell className="font-mono text-xs">{user.id}</TableCell>
                  <TableCell>
                    <Badge variant={user.source === "sync" ? "outline" : "secondary"}>
                      {i18n.t(user.source === "sync"
                        ? "console.users.filters.sourceSync"
                        : "console.users.filters.sourceBackend")}
                    </Badge>
                  </TableCell>
                  <TableCell>
                    <div className="flex items-center gap-2">
                      <Avatar size="sm">
                        <AvatarFallback>{initial}</AvatarFallback>
                      </Avatar>
                      <div className="min-w-0">
                        <p className="truncate font-medium">{user.displayName ?? "—"}</p>
                        <p className="truncate text-xs text-muted-foreground">{user.loginName}</p>
                      </div>
                    </div>
                  </TableCell>
                  <TableCell>
                    <div className="flex flex-col gap-0.5 text-xs text-muted-foreground">
                      <span>手机: {user.phone ?? "—"}</span>
                      <span>邮箱: {user.email ?? "—"}</span>
                    </div>
                  </TableCell>
                  <TableCell>
                    {user.organizations.length === 0 ? (
                      <span className="text-muted-foreground">
                        {i18n.t("console.users.table.noOrganizations")}
                      </span>
                    ) : (
                      <div className="flex flex-col gap-0.5 text-xs">
                        {user.organizations.map((organization) => (
                          <span className="truncate" key={organization}>
                            {organization}
                          </span>
                        ))}
                      </div>
                    )}
                  </TableCell>
                  <TableCell>
                    <div className="flex items-center gap-3 text-sm">
                      <button
                        className="text-success hover:underline"
                        type="button"
                        onClick={() => onDetail(user)}
                      >
                        {i18n.t("console.users.table.detail")}
                      </button>
                      <DropdownMenu>
                        <DropdownMenuTrigger className="flex items-center gap-1 text-success outline-none hover:underline focus-visible:ring-3 focus-visible:ring-ring/50">
                          {i18n.t("console.users.table.view")}
                          <HugeiconsIcon icon={ArrowDown01Icon} size={12} strokeWidth={2} />
                        </DropdownMenuTrigger>
                        <DropdownMenuContent className="w-40">
                          <DropdownMenuItem onClick={() => onLoginRecords(user)}>
                            {i18n.t("console.users.table.loginRecords")}
                          </DropdownMenuItem>
                          <DropdownMenuItem onClick={() => onBindings(user)}>
                            {i18n.t("console.users.table.thirdPartyBindings")}
                          </DropdownMenuItem>
                        </DropdownMenuContent>
                      </DropdownMenu>
                      <DropdownMenu>
                        <DropdownMenuTrigger className="flex items-center gap-1 text-primary outline-none hover:underline focus-visible:ring-3 focus-visible:ring-ring/50">
                          {i18n.t("console.users.table.edit")}
                          <HugeiconsIcon icon={ArrowDown01Icon} size={12} strokeWidth={2} />
                        </DropdownMenuTrigger>
                        <DropdownMenuContent className="w-40">
                          <DropdownMenuItem onClick={() => onEdit(user)}>
                            {i18n.t("console.users.table.editProfile")}
                          </DropdownMenuItem>
                          <DropdownMenuItem onClick={() => onPassword(user)}>
                            {i18n.t("console.users.table.changePassword")}
                          </DropdownMenuItem>
                        </DropdownMenuContent>
                      </DropdownMenu>
                      <button
                        className="text-destructive hover:underline"
                        type="button"
                        onClick={() => onDelete(user)}
                      >
                        {i18n.t("console.users.table.delete")}
                      </button>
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