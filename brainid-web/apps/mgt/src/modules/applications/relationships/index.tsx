import {
  Button,
  Select,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
  toast
} from "@brainid/share-ui";
import { useState } from "react";

import { FilterLabel } from "../../../components/filter-label";
import { MgtPage } from "../../../components/mgt-page";
import { RowAction } from "../../../components/row-action";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { appsApi } from "../../../lib/applications";
import { useApplicationOptions } from "../access-control/hooks/use-application-options";
import { LinkEditorDialog } from "./components/link-editor-dialog";
import { useApplicationLinks } from "./hooks/use-application-links";

export function ApplicationRelationshipsPage() {
  useLocale();
  const [applicationId, setApplicationId] = useState("");
  const { applications } = useApplicationOptions();
  const { view, loading, error, reload } = useApplicationLinks(
    applicationId === "" ? null : applicationId
  );
  const [editorOpen, setEditorOpen] = useState(false);

  async function replace(ids: string[]) {
    if (applicationId === "") {
      return;
    }
    try {
      await appsApi.updateApplicationLinks({
        applicationId,
        applicationLinksUpdateRequest: { applicationIds: ids }
      });
      toast.success(i18n.t("console.applicationRelationships.messages.saved"));
      reload();
    } catch {
      toast.error(i18n.t("console.applicationRelationships.messages.saveFailed"));
    }
  }

  const items = view?.items ?? [];

  return (
    <MgtPage title={i18n.t("console.applicationRelationships.title")}>
      <div className="flex flex-col gap-4">
        <div className="flex flex-wrap items-center gap-3">
          <FilterLabel>{i18n.t("console.applicationRelationships.application")}:</FilterLabel>
          <Select
            ariaLabel={i18n.t("console.applicationRelationships.application")}
            className="w-96"
            options={applications.map((application) => ({
              label: `${application.name}（${application.clientId}）`,
              value: application.id
            }))}
            placeholder={i18n.t("console.applicationRelationships.applicationPlaceholder")}
            value={applicationId}
            onValueChange={setApplicationId}
          />
        </div>

        {applicationId === "" ? (
          <div className="rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center text-sm text-muted-foreground">
            {i18n.t("console.applicationRelationships.selectApplicationHint")}
          </div>
        ) : error ? (
          <div className="flex flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-12 text-center">
            <p className="text-sm text-muted-foreground">
              {i18n.t("console.applicationRelationships.messages.loadFailed")}
            </p>
            <Button size="sm" type="button" variant="outline" onClick={reload}>
              {i18n.t("console.applications.table.retry")}
            </Button>
          </div>
        ) : (
          <div className="overflow-hidden rounded-xl border border-border bg-card">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-border px-4 py-3">
              <span className="text-sm text-muted-foreground">
                {i18n.t("console.applicationRelationships.summary", {
                  count: i18n.formatNumber(items.length)
                })}
              </span>
              <Button size="sm" type="button" onClick={() => setEditorOpen(true)}>
                {i18n.t("console.applicationRelationships.actions.edit")}
              </Button>
            </div>
            <div className={loading ? "opacity-60 transition-opacity" : "transition-opacity"}>
              <Table>
                <TableHeader>
                  <TableRow className="bg-muted/40 hover:bg-muted/40">
                    <TableHead>{i18n.t("console.applicationRelationships.table.name")}</TableHead>
                    <TableHead>
                      {i18n.t("console.applicationRelationships.table.clientId")}
                    </TableHead>
                    <TableHead className="w-32">
                      {i18n.t("console.applicationRelationships.table.actions")}
                    </TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {items.length === 0 ? (
                    <TableRow>
                      <TableCell className="py-10 text-center text-muted-foreground" colSpan={3}>
                        {i18n.t("console.applicationRelationships.table.empty")}
                      </TableCell>
                    </TableRow>
                  ) : (
                    items.map((target) => (
                      <TableRow key={target.id}>
                        <TableCell className="font-medium">{target.name}</TableCell>
                        <TableCell className="text-muted-foreground">
                          {target.clientId}
                        </TableCell>
                        <TableCell>
                          <RowAction
                            variant="link-destructive"
                            onClick={() =>
                              void replace(
                                items
                                  .filter((entry) => entry.id !== target.id)
                                  .map((entry) => entry.id)
                              )}
                          >
                            {i18n.t("console.applicationRelationships.actions.remove")}
                          </RowAction>
                        </TableCell>
                      </TableRow>
                    ))
                  )}
                </TableBody>
              </Table>
            </div>
          </div>
        )}
      </div>

      {editorOpen ? (
        <LinkEditorDialog
          currentApplicationId={applicationId}
          linkedIds={items.map((target) => target.id)}
          options={applications}
          onOpenChange={(open) => {
            if (!open) {
              setEditorOpen(false);
            }
          }}
          onConfirm={(ids) => {
            setEditorOpen(false);
            void replace(ids);
          }}
        />
      ) : null}
    </MgtPage>
  );
}