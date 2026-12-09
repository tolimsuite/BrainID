import {
  Button,
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle
} from "@brainid/share-ui";

import { i18n } from "../../../i18n";
import { useUserDetail } from "../hooks/use-user-detail";
import { UserBindingsSection, UserLoginsSection } from "./user-detail-dialog";

export type UserViewMode = "logins" | "bindings";

export function UserViewDialog({
  mode,
  onOpenChange,
  open,
  userId
}: Readonly<{
  mode: UserViewMode;
  onOpenChange: (open: boolean) => void;
  open: boolean;
  userId: string | null;
}>) {
  const { detail, error, loading } = useUserDetail(open ? userId : null);
  const title = i18n.t(mode === "logins"
    ? "console.users.table.loginRecords"
    : "console.users.table.thirdPartyBindings");

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-h-[85vh] overflow-y-auto sm:max-w-2xl">
        <DialogHeader>
          <DialogTitle>{title}</DialogTitle>
        </DialogHeader>
        {loading ? (
          <p className="py-8 text-center text-sm text-muted-foreground">
            {i18n.t("console.users.table.loading")}
          </p>
        ) : error || detail === null ? (
          <p className="py-8 text-center text-sm text-muted-foreground">
            {i18n.t("console.users.detail.loadFailed")}
          </p>
        ) : mode === "logins" ? (
          <UserLoginsSection records={detail.recentLogins} />
        ) : (
          <UserBindingsSection bindings={detail.bindings} />
        )}
        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            {i18n.t("console.users.detail.close")}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}