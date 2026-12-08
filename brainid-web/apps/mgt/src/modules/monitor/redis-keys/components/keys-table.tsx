import type { RedisKeyInfo, RedisKeyValue } from "@brainid/api-client";
import { Button } from "@brainid/share-ui";

import { PanelEmpty } from "../../../../components/charts/panel-empty";
import { i18n } from "../../../../i18n";
import { formatTtl, typeLabelKey } from "../model";

export interface RowValue {
  error?: boolean;
  loading?: boolean;
  value?: RedisKeyValue;
}

interface KeysTableProps {
  error: boolean;
  hasMore: boolean;
  keys: RedisKeyInfo[];
  loading: boolean;
  onDelete: (key: string) => void;
  onEditTtl: (item: RedisKeyInfo) => void;
  onEditValue: (key: string) => void;
  onLoad: (key: string) => void;
  onLoadMore: () => void;
  onToggle: (key: string) => void;
  onToggleAll: (keys: string[]) => void;
  selected: Set<string>;
  values: Record<string, RowValue>;
}

const actionClass =
  "text-xs font-medium text-primary outline-none hover:underline focus-visible:ring-3 focus-visible:ring-ring/50";

export function KeysTable({
  error,
  hasMore,
  keys,
  loading,
  onDelete,
  onEditTtl,
  onEditValue,
  onLoad,
  onLoadMore,
  onToggle,
  onToggleAll,
  selected,
  values
}: Readonly<KeysTableProps>) {
  const allSelected = keys.length > 0 && keys.every((item) => selected.has(item.name));

  if (error) {
    return (
      <p className="py-8 text-center text-sm text-muted-foreground">
        {i18n.t("console.redisKeys.error")}
      </p>
    );
  }

  if (keys.length === 0) {
    return (
      <PanelEmpty
        message={loading ? i18n.t("console.redisKeys.loading") : i18n.t("console.redisKeys.empty")}
      />
    );
  }

  return (
    <div className="flex flex-col gap-3">
      <div className="overflow-x-auto">
        <table className="w-full min-w-[720px] border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-border text-xs text-muted-foreground">
              <th className="w-10 px-2 py-2">
                <input
                  aria-label={i18n.t("console.redisKeys.columns.select")}
                  checked={allSelected}
                  type="checkbox"
                  onChange={() => onToggleAll(keys.map((item) => item.name))}
                />
              </th>
              <th className="px-2 py-2 font-medium">{i18n.t("console.redisKeys.columns.key")}</th>
              <th className="w-24 px-2 py-2 font-medium">{i18n.t("console.redisKeys.columns.type")}</th>
              <th className="px-2 py-2 font-medium">{i18n.t("console.redisKeys.columns.value")}</th>
              <th className="w-28 px-2 py-2 font-medium">{i18n.t("console.redisKeys.columns.ttl")}</th>
              <th className="w-56 px-2 py-2 font-medium">
                {i18n.t("console.redisKeys.columns.actions")}
              </th>
            </tr>
          </thead>
          <tbody>
            {keys.map((item) => {
              const row = values[item.name];
              return (
                <tr className="border-b border-border/60 align-top" key={item.name}>
                  <td className="px-2 py-3">
                    <input
                      aria-label={item.name}
                      checked={selected.has(item.name)}
                      type="checkbox"
                      onChange={() => onToggle(item.name)}
                    />
                  </td>
                  <td className="max-w-64 px-2 py-3 font-mono text-xs break-all">{item.name}</td>
                  <td className="px-2 py-3 text-xs text-muted-foreground">
                    {i18n.t(typeLabelKey(item.type))}
                  </td>
                  <td className="px-2 py-3">
                    {row?.loading ? (
                      <span className="text-xs text-muted-foreground">
                        {i18n.t("console.redisKeys.loadingValue")}
                      </span>
                    ) : row?.value ? (
                      <span className="line-clamp-2 font-mono text-xs break-all">
                        {row.value.value === ""
                          ? i18n.t("console.redisKeys.dialogs.emptyValue")
                          : row.value.value}
                      </span>
                    ) : (
                      <Button size="xs" type="button" variant="outline" onClick={() => onLoad(item.name)}>
                        {i18n.t("console.redisKeys.load")}
                      </Button>
                    )}
                  </td>
                  <td className="px-2 py-3 text-xs text-muted-foreground tabular-nums">
                    {formatTtl(Number(item.ttlSeconds))}
                  </td>
                  <td className="px-2 py-3">
                    <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
                      <button className={actionClass} type="button" onClick={() => onLoad(item.name)}>
                        {i18n.t("console.redisKeys.actions.query")}
                      </button>
                      <button className={actionClass} type="button" onClick={() => onEditValue(item.name)}>
                        {i18n.t("console.redisKeys.actions.editValue")}
                      </button>
                      <button className={actionClass} type="button" onClick={() => onEditTtl(item)}>
                        {i18n.t("console.redisKeys.actions.editTtl")}
                      </button>
                      <button
                        className="text-xs font-medium text-destructive outline-none hover:underline focus-visible:ring-3 focus-visible:ring-destructive/30"
                        type="button"
                        onClick={() => onDelete(item.name)}
                      >
                        {i18n.t("console.redisKeys.actions.delete")}
                      </button>
                    </div>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
      {hasMore ? (
        <div className="flex justify-center">
          <Button disabled={loading} size="sm" type="button" variant="outline" onClick={onLoadMore}>
            {loading ? i18n.t("console.redisKeys.loading") : i18n.t("console.redisKeys.loadMore")}
          </Button>
        </div>
      ) : null}
    </div>
  );
}