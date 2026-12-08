import { i18n } from "../../../i18n";

const TYPE_LABEL_KEYS: Record<string, string> = {
  string: "console.redisKeys.types.string",
  hash: "console.redisKeys.types.hash",
  list: "console.redisKeys.types.list",
  set: "console.redisKeys.types.set",
  zset: "console.redisKeys.types.zset",
  none: "console.redisKeys.types.none"
};

export function typeLabelKey(type: string): string {
  return TYPE_LABEL_KEYS[type] ?? "console.redisKeys.types.other";
}

export function formatTtl(ttlSeconds: number): string {
  if (ttlSeconds === -1) {
    return i18n.t("console.redisKeys.ttl.permanent");
  }
  if (ttlSeconds < 0) {
    return i18n.t("console.redisKeys.ttl.missing");
  }
  return `${i18n.formatNumber(ttlSeconds)}s`;
}