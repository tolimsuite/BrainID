import { Button } from "@brainid/share-ui";

import { i18n } from "../../../../i18n";
import { PAGE_SIZES } from "../model";

interface PaginationProps {
  loading: boolean;
  onPage: (page: number) => void;
  onSize: (size: number) => void;
  page: number;
  size: number;
  total: number;
}

export function Pagination({
  loading,
  onPage,
  onSize,
  page,
  size,
  total
}: Readonly<PaginationProps>) {
  const pages = Math.max(1, Math.ceil(total / size));

  return (
    <div className="flex flex-wrap items-center justify-between gap-3 border-t border-border px-4 py-3 text-xs text-muted-foreground">
      <span>
        {i18n.t("console.apiRequestMonitor.pagination.total", {
          count: i18n.formatNumber(total)
        })}
      </span>
      <div className="flex flex-wrap items-center gap-2">
        <select
          aria-label={i18n.t("console.apiRequestMonitor.pagination.sizeLabel")}
          className="h-8 rounded-md border border-input bg-transparent px-2 text-xs shadow-xs outline-none focus-visible:ring-3 focus-visible:ring-ring/50 dark:bg-input/30"
          name="size"
          value={size}
          onChange={(event) => onSize(Number(event.target.value))}
        >
          {PAGE_SIZES.map((option) => (
            <option key={option} value={option}>
              {i18n.t("console.apiRequestMonitor.pagination.size", { size: option })}
            </option>
          ))}
        </select>
        <Button
          disabled={loading || page <= 1}
          size="sm"
          type="button"
          variant="outline"
          onClick={() => onPage(page - 1)}
        >
          {i18n.t("console.apiRequestMonitor.pagination.previous")}
        </Button>
        <span className="tabular-nums">
          {i18n.t("console.apiRequestMonitor.pagination.page", { page, pages })}
        </span>
        <Button
          disabled={loading || page >= pages}
          size="sm"
          type="button"
          variant="outline"
          onClick={() => onPage(page + 1)}
        >
          {i18n.t("console.apiRequestMonitor.pagination.next")}
        </Button>
      </div>
    </div>
  );
}