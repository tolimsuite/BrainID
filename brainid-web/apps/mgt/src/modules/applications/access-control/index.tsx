import type { AccessTarget } from "@brainid/api-client";
import {
  Button,
  Select,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
  Tabs,
  TabsContent,
  TabsList,
  TabsTrigger,
  toast
} from "@brainid/share-ui";
import { useState } from "react";

import { FilterLabel } from "../../../components/filter-label";
import { MgtPage } from "../../../components/mgt-page";
import { RowAction } from "../../../components/row-action";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { appsApi } from "../../../lib/applications";
import { useApplicationAccess } from "./hooks/use-application-access";
import { useApplicationOptions } from "./hooks/use-application-options";
import { AccessEditorDialog } from "./components/access-editor-dialog";
import type { AccessType } from "./components/access-editor-dialog";

const TAB_LABELS: Record<AccessType, string> = {
  organizations: "console.accessControl.tabs.organizations",
  users: "console.accessControl.tabs.users",
  groups: "console.accessControl.tabs.groups"
};

function grantedList(
  view: { organizations: AccessTarget[]; users: AccessTarget[]; groups: AccessTarget[] } | null,
  type: AccessType
): AccessTarget[] {
  if (view === null) {
    return [];
  }
  return view[type];
}

export function AccessControlPage() {
  useLocale();
  const [applicationId, setApplicationId] = useState("");
  const { applications } = useApplicationOptions();
  const { view, loading, error, reload } = useApplicationAccess(
    applicationId === "" ? null : applicationId
  );
  const [tab, setTab] = useState<AccessType>("organizations");
  const [editorType, setEditorType] = useState<AccessType | null>(null);
  const selectedApplication = applications.find((application) => application.id === applicationId);

  async function replace(type: AccessType, ids: string[]) {
    if (applicationId === "" || view === null) {
      return;
    }
    try {
      await appsApi.updateApplicationAccess({
        applicationId,
        applicationAccessUpdateRequest: {
          organizationIds: type === "organizations"
            ? ids
            : view.organizations.map((target) => target.id),
          userIds: type === "users" ? ids : view.users.map((target) => target.id),
          groupIds: type === "groups" ? ids : view.groups.map((target) => target.id)
        }
      });
      toast.success(i18n.t("console.accessControl.messages.saved"));
      reload();
    } catch {
      toast.error(i18n.t("console.accessControl.messages.saveFailed"));
    }
  }

  function renderGrants(type: AccessType) {
    const targets = grantedList(view, type);
    return (
      <div className="overflow-hidden rounded-xl border border-border bg-card">
        <div className="flex flex-wrap items-center justify-between gap-2 border-b border-border px-4 py-3">
          <span className="text-sm text-muted-foreground">
            {i18n.t("console.accessControl.summary", {
              count: i18n.formatNumber(targets.length)
            })}
          </span>
          <Button size="sm" type="button" onClick={() => setEditorType(type)}>
            {i18n.t("console.accessControl.actions.edit")}
          </Button>
        </div>
        <Table>
          <TableHeader>
            <TableRow className="bg-muted/40 hover:bg-muted/40">
              <TableHead>{i18n.t("console.accessControl.table.name")}</TableHead>
              <TableHead>{i18n.t("console.accessControl.table.secondary")}</TableHead>
              <TableHead className="w-32">
                {i18n.t("console.accessControl.table.actions")}
              </TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {targets.length === 0 ? (
              <TableRow>
                <TableCell className="py-10 text-center text-muted-foreground" colSpan={3}>
                  {i18n.t("console.accessControl.table.empty")}
                </TableCell>
              </TableRow>
            ) : (
              targets.map((target) => (
                <TableRow key={target.id}>
                  <TableCell className="font-medium">{target.name}</TableCell>
                  <TableCell className="text-muted-foreground">{target.secondary ?? "—"}</TableCell>
                  <TableCell>
                    <RowAction
                      variant="link-destructive"
                      onClick={() =>
                        void replace(
                          type,
                          targets.filter((entry) => entry.id !== target.id).map((entry) => entry.id)
                        )}
                    >
                      {i18n.t("console.accessControl.actions.remove")}
                    </RowAction>
                  </TableCell>
                </TableRow>
              ))
            )}
          </TableBody>
        </Table>
      </div>
    );
  }

  return (
    <MgtPage title={i18n.t("console.accessControl.title")}>
      <div className="flex flex-col gap-4">
        <div className="flex flex-wrap items-center gap-3">
          <FilterLabel>{i18n.t("console.accessControl.application")}:</FilterLabel>
          <Select
            ariaLabel={i18n.t("console.accessControl.application")}
            className="w-96"
            options={applications.map((application) => ({
              label: `${application.name}（${application.clientId}）`,
              value: application.id
            }))}
            placeholder={i18n.t("console.accessControl.applicationPlaceholder")}
            value={applicationId}
            onValueChange={setApplicationId}
          />
        </div>

        {applicationId === "" ? (
          <div className="rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center text-sm text-muted-foreground">
            {i18n.t("console.accessControl.selectApplicationHint")}
          </div>
        ) : error ? (
          <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
            <p className="text-sm text-muted-foreground">
              {i18n.t("console.accessControl.messages.loadFailed")}
            </p>
            <Button size="sm" type="button" variant="outline" onClick={reload}>
              {i18n.t("console.applications.table.retry")}
            </Button>
          </div>
        ) : (
          <div className="flex flex-col gap-3">
            {selectedApplication?.isPublic ? (
              <p className="text-xs text-muted-foreground">
                {i18n.t("console.accessControl.publicHint")}
              </p>
            ) : null}
            <Tabs
              className={loading ? "opacity-60 transition-opacity" : "transition-opacity"}
              value={tab}
              onValueChange={(value) => setTab(value as AccessType)}
            >
              <TabsList aria-label={i18n.t("console.accessControl.title")} variant="line">
                <TabsTrigger value="organizations">
                  {i18n.t("console.accessControl.tabs.organizations")}
                </TabsTrigger>
                <TabsTrigger value="users">
                  {i18n.t("console.accessControl.tabs.users")}
                </TabsTrigger>
                <TabsTrigger value="groups">
                  {i18n.t("console.accessControl.tabs.groups")}
                </TabsTrigger>
              </TabsList>
              <TabsContent className="mt-4" value="organizations">
                {renderGrants("organizations")}
              </TabsContent>
              <TabsContent className="mt-4" value="users">
                {renderGrants("users")}
              </TabsContent>
              <TabsContent className="mt-4" value="groups">
                {renderGrants("groups")}
              </TabsContent>
            </Tabs>
          </div>
        )}
      </div>

      {editorType !== null ? (
        <AccessEditorDialog
          grantedIds={grantedList(view, editorType).map((target) => target.id)}
          type={editorType}
          onOpenChange={(open) => {
            if (!open) {
              setEditorType(null);
            }
          }}
          onConfirm={(ids) => {
            const type = editorType;
            setEditorType(null);
            void replace(type, ids);
          }}
        />
      ) : null}
    </MgtPage>
  );
}