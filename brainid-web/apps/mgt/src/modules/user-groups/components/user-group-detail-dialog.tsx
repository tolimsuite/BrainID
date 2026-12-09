import {
  Badge,
  Button,
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Separator,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow
} from "@brainid/share-ui";

import { i18n } from "../../../i18n";
import { formatDateTime } from "../../../lib/format";
import { useUserGroupDetail } from "../hooks/use-user-group-detail";

function Info({ children, label }: Readonly<{ children: React.ReactNode; label: string }>) {
  return (
    <div className="flex flex-col gap-0.5">
      <span className="text-xs text-muted-foreground">{label}</span>
      <span className="text-sm break-words">{children}</span>
    </div>
  );
}

export function UserGroupDetailDialog({
  groupId,
  onOpenChange,
  open
}: Readonly<{
  groupId: string | null;
  onOpenChange: (open: boolean) => void;
  open: boolean;
}>) {
  const { detail, error, loading } = useUserGroupDetail(open ? groupId : null);

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-h-[90vh] overflow-y-auto sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle>{i18n.t("console.userGroups.detail.title")}</DialogTitle>
        </DialogHeader>
        {loading ? (
          <p className="py-8 text-center text-sm text-muted-foreground">
            {i18n.t("console.userGroups.table.loading")}
          </p>
        ) : error || detail === null ? (
          <p className="py-8 text-center text-sm text-muted-foreground">
            {i18n.t("console.userGroups.detail.loadFailed")}
          </p>
        ) : (
          <div className="flex flex-col gap-5">
            <div className="grid grid-cols-1 gap-x-8 gap-y-3 md:grid-cols-3">
              <Info label={i18n.t("console.userGroups.detail.name")}>{detail.name}</Info>
              <Info label={i18n.t("console.userGroups.detail.code")}>{detail.code}</Info>
              <Info label={i18n.t("console.userGroups.detail.status")}>
                <Badge variant={detail.status === "normal" ? "success" : "destructive"}>
                  {i18n.t(detail.status === "normal"
                    ? "console.userGroups.filters.statusNormal"
                    : "console.userGroups.filters.statusDisabled")}
                </Badge>
              </Info>
              <Info label={i18n.t("console.userGroups.detail.memberCount")}>
                {i18n.formatNumber(Number(detail.memberCount))}
              </Info>
              <Info label={i18n.t("console.userGroups.detail.createdAt")}>
                {detail.createdAt ? formatDateTime(detail.createdAt) : "—"}
              </Info>
              <Info label={i18n.t("console.userGroups.detail.updatedAt")}>
                {detail.updatedAt ? formatDateTime(detail.updatedAt) : "—"}
              </Info>
            </div>
            <div className="flex items-center gap-3">
              <h3 className="shrink-0 text-sm font-semibold">
                {i18n.t("console.userGroups.detail.members")}
              </h3>
              <Separator className="flex-1" />
            </div>
            {detail.members.length === 0 ? (
              <p className="rounded-lg border border-dashed border-border px-4 py-8 text-center text-sm text-muted-foreground">
                {i18n.t("console.userGroups.detail.noMembers")}
              </p>
            ) : (
              <div className="overflow-hidden rounded-lg border border-border">
                <Table>
                  <TableHeader>
                    <TableRow className="bg-muted/40 hover:bg-muted/40">
                      <TableHead>{i18n.t("console.userGroups.detail.loginName")}</TableHead>
                      <TableHead>{i18n.t("console.userGroups.detail.displayName")}</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {detail.members.map((member) => (
                      <TableRow key={member.accountId}>
                        <TableCell className="font-mono text-xs">{member.loginName}</TableCell>
                        <TableCell>{member.displayName ?? "—"}</TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </div>
            )}
          </div>
        )}
        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            {i18n.t("console.userGroups.detail.close")}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}