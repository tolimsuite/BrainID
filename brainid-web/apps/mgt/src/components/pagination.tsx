import { Button, Select } from "@brainid/share-ui";

import { i18n } from "../i18n";

export const PAGE_SIZES = [20, 50, 100] as const;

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
        {i18n.t("console.common.pagination.total", {
          count: i18n.formatNumber(total)
        })}
      </span>
      <div className="flex flex-wrap items-center gap-2">
        <Select
          ariaLabel={i18n.t("console.common.pagination.sizeLabel")}
          className="h-8 w-32 text-xs"
          value={String(size)}
          onValueChange={(value) => onSize(Number(value))}
          options={PAGE_SIZES.map((option) => ({
            value: String(option),
            label: i18n.t("console.common.pagination.size", { size: option })
          }))}
        />
        <Button
          disabled={loading || page <= 1}
          size="sm"
          type="button"
          variant="outline"
          onClick={() => onPage(page - 1)}
        >
          {i18n.t("console.common.pagination.previous")}
        </Button>
        <span className="tabular-nums">
          {i18n.t("console.common.pagination.page", { page, pages })}
        </span>
        <Button
          disabled={loading || page >= pages}
          size="sm"
          type="button"
          variant="outline"
          onClick={() => onPage(page + 1)}
        >
          {i18n.t("console.common.pagination.next")}
        </Button>
      </div>
    </div>
  );
}