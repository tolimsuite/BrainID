import type { RedisKeyInfo } from "@brainid/api-client";
import { Button, Input, toast } from "@brainid/share-ui";
import { useState } from "react";
import type { FormEvent } from "react";

import { Panel } from "../../../components/charts/panel";
import { MgtPage } from "../../../components/mgt-page";
import { useLocale } from "../../../hooks/use-locale";
import { i18n } from "../../../i18n";
import { monitorApi } from "../../../lib/monitor";
import { KeyDialogs } from "./components/key-dialogs";
import type { KeyDialogState } from "./components/key-dialogs";
import { KeysTable } from "./components/keys-table";
import type { RowValue } from "./components/keys-table";
import { RedisProperties } from "./components/redis-properties";
import { WarningBanner } from "./components/warning-banner";
import { useRedisKeys } from "./hooks/use-redis-keys";
import { useRedisProperties } from "./hooks/use-redis-properties";

export function RedisKeysPage() {
  useLocale();
  const [exact, setExact] = useState(false);
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [values, setValues] = useState<Record<string, RowValue>>({});
  const [dialog, setDialog] = useState<KeyDialogState | null>(null);

  const keysState = useRedisKeys(exact);
  const properties = useRedisProperties();

  function refreshAll() {
    keysState.refresh();
    properties.reload();
    setValues({});
    setSelected(new Set());
  }

  function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    keysState.submit();
  }

  function toggle(key: string) {
    setSelected((previous) => {
      const next = new Set(previous);
      if (next.has(key)) {
        next.delete(key);
      } else {
        next.add(key);
      }
      return next;
    });
  }

  function toggleAll(keys: string[]) {
    setSelected((previous) =>
      keys.every((key) => previous.has(key)) ? new Set() : new Set(keys)
    );
  }

  async function loadValue(key: string) {
    setValues((previous) => ({ ...previous, [key]: { loading: true } }));
    try {
      const response = await monitorApi.getRedisKeyValue({ key });
      setValues((previous) => ({ ...previous, [key]: { value: response.data } }));
    } catch {
      setValues((previous) => ({ ...previous, [key]: { error: true } }));
      toast.error(i18n.t("console.redisKeys.messages.failure"));
    }
  }

  async function openEditValue(key: string) {
    let current = values[key]?.value?.value;
    if (current === undefined) {
      try {
        const response = await monitorApi.getRedisKeyValue({ key });
        current = response.data.value;
        setValues((previous) => ({ ...previous, [key]: { value: response.data } }));
      } catch {
        toast.error(i18n.t("console.redisKeys.messages.failure"));
        return;
      }
    }
    if (current === undefined) {
      return;
    }
    setDialog({ kind: "value", key, initialValue: current });
  }

  function openEditTtl(item: RedisKeyInfo) {
    setDialog({ kind: "ttl", key: item.name, initialTtl: Number(item.ttlSeconds) });
  }

  async function createKey(key: string, value: string, ttlSeconds: number | null) {
    try {
      await monitorApi.createRedisKey({
        redisKeyCreateRequest: { key, value, ttlSeconds: ttlSeconds ?? undefined }
      });
      toast.success(i18n.t("console.redisKeys.messages.created"));
      setDialog(null);
      refreshAll();
    } catch {
      toast.error(i18n.t("console.redisKeys.messages.failure"));
    }
  }

  async function updateValue(key: string, value: string) {
    try {
      await monitorApi.updateRedisKeyValue({
        redisKeyValueUpdateRequest: { key, value }
      });
      toast.success(i18n.t("console.redisKeys.messages.valueUpdated"));
      setDialog(null);
      refreshAll();
    } catch {
      toast.error(i18n.t("console.redisKeys.messages.failure"));
    }
  }

  async function updateTtl(key: string, ttlSeconds: number) {
    try {
      await monitorApi.updateRedisKeyTtl({
        redisKeyTtlUpdateRequest: { key, ttlSeconds }
      });
      toast.success(i18n.t("console.redisKeys.messages.ttlUpdated"));
      setDialog(null);
      refreshAll();
    } catch {
      toast.error(i18n.t("console.redisKeys.messages.failure"));
    }
  }

  async function deleteKey(key: string) {
    try {
      await monitorApi.deleteRedisKey({ key });
      toast.success(i18n.t("console.redisKeys.messages.deleted"));
      setDialog(null);
      refreshAll();
    } catch {
      toast.error(i18n.t("console.redisKeys.messages.failure"));
    }
  }

  async function deleteSelected() {
    const keys = [...selected];
    try {
      const response = await monitorApi.deleteRedisKeys({
        redisKeyDeleteRequest: { keys }
      });
      toast.success(
        i18n.t("console.redisKeys.messages.batchDeleted", {
          count: response.data.deleted
        })
      );
      setDialog(null);
      refreshAll();
    } catch {
      toast.error(i18n.t("console.redisKeys.messages.failure"));
    }
  }

  return (
    <MgtPage title={i18n.t("console.redisKeys.title")}>
      <div className="flex flex-col gap-4">
        <RedisProperties
          data={properties.data}
          refreshing={properties.loading}
          onRefresh={refreshAll}
        />
        <WarningBanner />
        <Panel title={i18n.t("console.redisKeys.search.label")}>
          <form className="mb-4 flex flex-wrap items-center gap-2" onSubmit={onSubmit}>
            <Input
              aria-label={i18n.t("console.redisKeys.search.label")}
              className="h-9 max-w-md font-mono"
              placeholder={
                exact
                  ? i18n.t("console.redisKeys.search.exactPlaceholder")
                  : i18n.t("console.redisKeys.search.fuzzyPlaceholder")
              }
              value={keysState.pattern}
              onChange={(event) => keysState.setPattern(event.target.value)}
            />
            <Button size="sm" type="submit">
              {i18n.t("console.redisKeys.search.submit")}
            </Button>
            <Button
              size="sm"
              type="button"
              variant="secondary"
              onClick={() => setDialog({ kind: "add" })}
            >
              {i18n.t("console.redisKeys.search.add")}
            </Button>
            <Button
              disabled={selected.size === 0}
              size="sm"
              type="button"
              variant="destructive"
              onClick={() => setDialog({ kind: "batch", count: selected.size })}
            >
              {i18n.t("console.redisKeys.search.batchDelete")}
            </Button>
            <Button
              size="sm"
              type="button"
              variant="outline"
              onClick={() => setExact((value) => !value)}
            >
              {exact
                ? i18n.t("console.redisKeys.search.toFuzzy")
                : i18n.t("console.redisKeys.search.toExact")}
            </Button>
          </form>
          <KeysTable
            error={keysState.error}
            hasMore={keysState.hasMore}
            keys={keysState.keys}
            loading={keysState.loading}
            selected={selected}
            values={values}
            onDelete={(key) => setDialog({ kind: "delete", key })}
            onEditTtl={openEditTtl}
            onEditValue={(key) => void openEditValue(key)}
            onLoad={(key) => void loadValue(key)}
            onLoadMore={() => void keysState.loadMore()}
            onToggle={toggle}
            onToggleAll={toggleAll}
          />
        </Panel>
      </div>
      <KeyDialogs
        dialog={dialog}
        onBatchDelete={deleteSelected}
        onClose={() => setDialog(null)}
        onCreate={createKey}
        onDelete={deleteKey}
        onUpdateTtl={updateTtl}
        onUpdateValue={updateValue}
      />
    </MgtPage>
  );
}