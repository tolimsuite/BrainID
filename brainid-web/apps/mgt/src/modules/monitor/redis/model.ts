import type { RedisCommandCount } from "@brainid/api-client";

import { i18n } from "../../../i18n";

const COMMAND_COLORS = [
  "var(--chart-2)",
  "var(--chart-3)",
  "var(--chart-1)",
  "var(--chart-4)",
  "var(--chart-5)",
  "var(--primary)",
  "var(--destructive)",
  "var(--muted-foreground)"
];

export interface CommandSlice {
  color: string;
  label: string;
  value: number;
}

export function commandSlices(commands: RedisCommandCount[]): CommandSlice[] {
  const top = commands.slice(0, 8);
  const rest = commands.slice(8).reduce((sum, command) => sum + Number(command.calls), 0);
  const slices = top.map((command, index) => ({
    color: COMMAND_COLORS[index % COMMAND_COLORS.length],
    label: command.name,
    value: Number(command.calls)
  }));
  if (rest > 0) {
    slices.push({
      color: "var(--border)",
      label: i18n.t("console.redis.commands.other"),
      value: rest
    });
  }
  return slices;
}