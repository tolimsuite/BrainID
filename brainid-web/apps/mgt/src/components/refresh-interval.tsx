import { ArrowDown01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { cn } from "@brainid/share-ui";
import { useEffect, useState } from "react";

import { useLocale } from "../hooks/use-locale";
import { i18n } from "../i18n";

const OPTIONS = [0, 5_000, 10_000, 30_000, 60_000, 120_000, 300_000];

interface RefreshIntervalProps {
  onChange: (millis: number) => void;
  value: number;
}

export function RefreshInterval({ onChange, value }: Readonly<RefreshIntervalProps>) {
  useLocale();
  const [open, setOpen] = useState(false);

  useEffect(() => {
    if (!open) {
      return;
    }
    function close() {
      setOpen(false);
    }
    function onPointerDown(event: globalThis.MouseEvent) {
      const target = event.target as Element | null;
      if (target?.closest("[data-refresh-interval]")) {
        return;
      }
      close();
    }
    function onKeyDown(event: KeyboardEvent) {
      if (event.key === "Escape") {
        close();
      }
    }
    document.addEventListener("pointerdown", onPointerDown);
    document.addEventListener("keydown", onKeyDown);
    return () => {
      document.removeEventListener("pointerdown", onPointerDown);
      document.removeEventListener("keydown", onKeyDown);
    };
  }, [open]);

  function label(millis: number): string {
    return millis === 0 ? i18n.t("console.refresh.off") : `${millis / 1000}s`;
  }

  return (
    <div className="relative" data-refresh-interval>
      <button
        aria-expanded={open}
        aria-haspopup="listbox"
        aria-label={i18n.t("console.refresh.label")}
        className="flex h-9 items-center gap-2 rounded-lg border border-border bg-background px-3 text-sm font-medium text-foreground shadow-xs transition-colors outline-none hover:bg-accent focus-visible:ring-3 focus-visible:ring-ring/50"
        type="button"
        onClick={() => setOpen((previous) => !previous)}
      >
        {label(value)}
        <HugeiconsIcon
          className="text-muted-foreground"
          icon={ArrowDown01Icon}
          size={14}
          strokeWidth={1.7}
        />
      </button>
      {open ? (
        <div
          aria-label={i18n.t("console.refresh.label")}
          className="absolute top-full right-0 z-30 mt-1 w-28 rounded-lg border border-border bg-popover p-1.5 shadow-lg"
          role="listbox"
        >
          {OPTIONS.map((option) => (
            <button
              aria-selected={option === value}
              className={cn(
                "flex h-8 w-full items-center rounded-md px-2 text-sm outline-none",
                option === value
                  ? "bg-primary/10 font-medium text-primary"
                  : "text-foreground/80 hover:bg-accent hover:text-foreground"
              )}
              key={option}
              role="option"
              type="button"
              onClick={() => {
                onChange(option);
                setOpen(false);
              }}
            >
              {label(option)}
            </button>
          ))}
        </div>
      ) : null}
    </div>
  );
}