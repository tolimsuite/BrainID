import { Button } from "@brainid/share-ui";

import { i18n } from "../../../../i18n";

export function ApiRequestsError({ onRetry }: Readonly<{ onRetry: () => void }>) {
  return (
    <div className="flex flex-1 flex-col items-center justify-center gap-3 rounded-xl border border-dashed border-border bg-card/60 px-6 py-16 text-center">
      <p className="text-sm text-muted-foreground">{i18n.t("console.apiRequests.error")}</p>
      <Button size="sm" type="button" variant="outline" onClick={onRetry}>
        {i18n.t("console.apiRequests.retry")}
      </Button>
    </div>
  );
}